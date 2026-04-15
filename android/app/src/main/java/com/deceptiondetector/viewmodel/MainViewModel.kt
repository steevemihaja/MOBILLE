package com.deceptiondetector.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deceptiondetector.audio.AudioRecorder
import com.deceptiondetector.audio.AudioWindowBuffer
import com.deceptiondetector.data.DetectionHistoryRepository
import com.deceptiondetector.ml.AnalysisMode
import com.deceptiondetector.ml.AudioFeatureExtractor
import com.deceptiondetector.ml.AudioFeatureSet
import com.deceptiondetector.ml.DeceptionDetector
import com.deceptiondetector.ml.DetectionResult
import com.deceptiondetector.ml.SpeechVerdictEngine
import com.deceptiondetector.utils.AppSettingsStore
import com.deceptiondetector.speech.SpeechRecognitionController
import com.deceptiondetector.utils.NotificationHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.deceptiondetector.network.RemoteInferenceClient

class MainViewModel(
    private val audioRecorder: AudioRecorder,
    private val detector: DeceptionDetector,
    private val settingsStore: AppSettingsStore,
    private val historyRepository: DetectionHistoryRepository,
    private val speechRecognitionController: SpeechRecognitionController,
    private val speechVerdictEngine: SpeechVerdictEngine,
    private val notificationHelper: NotificationHelper
) : ViewModel() {

    private val extractor = AudioFeatureExtractor()
    private val windowBuffer = AudioWindowBuffer(WINDOW_SIZE)
    private val bufferLock = Any()
    private val analysisInFlight = AtomicBoolean(false)
    private val sessionToken = AtomicLong(0L)
    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val initialThreshold = settingsStore.loadThreshold(DEFAULT_THRESHOLD)
    private var lastAnalysisAt = 0L
    private var sessionAccumulatedMs = 0L
    private var currentRecordingStartMs: Long? = null
    private var timerJob: Job? = null
    private var usingSpeechRecognition = false
    private var lastTranscriptProcessed = ""
    private var speechTranscriptLog = ""

    private val _uiState = MutableStateFlow(
        MainUiState(
            detectorReady = speechRecognitionController.isAvailable() || detector.status.ready,
            detectorMessage = if (speechRecognitionController.isAvailable()) {
                "Reconnaissance vocale locale prete."
            } else {
                detector.status.message
            },
            analysisMode = if (speechRecognitionController.isAvailable()) {
                AnalysisMode.DEMO
            } else {
                detector.status.mode
            },
            threshold = initialThreshold,
            scoreLabel = "Analyse en attente",
            recognizedText = "",
            history = historyRepository.loadRecent(HISTORY_LIMIT),
            remoteEndpoint = settingsStore.loadRemoteEndpoint(),
            useRemoteAI = settingsStore.loadUseRemote(),
            statusTitle = if (speechRecognitionController.isAvailable()) "Analyse vocale prete" else "Mode local pret",
            statusSubtitle = if (speechRecognitionController.isAvailable()) {
                "Autorise le micro, puis parle pour obtenir Vrai ou Faux."
            } else {
                "L'app continue en mode local tant qu'un modele TFLite valide n'est pas fourni."
            }
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun setMicrophonePermission(granted: Boolean) {
        _uiState.update { current ->
            current.copy(
                microphoneGranted = granted,
                errorMessage = if (granted) null else "Autorise le micro avant de demarrer."
            )
        }
    }

    fun setThreshold(value: Float) {
        val clamped = value.coerceIn(MIN_THRESHOLD, MAX_THRESHOLD)
        settingsStore.saveThreshold(clamped)
        _uiState.update { current ->
            current.copy(threshold = clamped)
        }
    }

    fun setRemoteEndpoint(url: String) {
        settingsStore.saveRemoteEndpoint(url)
        _uiState.update { current ->
            current.copy(remoteEndpoint = url)
        }
    }

    fun setRemoteApiKey(key: String) {
        settingsStore.saveRemoteApiKey(key)
    }

    fun setUseRemoteAI(enabled: Boolean) {
        settingsStore.saveUseRemote(enabled)
        _uiState.update { current ->
            current.copy(useRemoteAI = enabled)
        }
    }

    fun getRemoteApiKey(): String {
        return settingsStore.loadRemoteApiKey()
    }

    fun toggleRecording() {
        if (!_uiState.value.microphoneGranted) {
            _uiState.update { current ->
                current.copy(
                    errorMessage = "Autorise le micro avant de demarrer."
                )
            }
            return
        }

        if (_uiState.value.isRecording) {
            stopAnalysis()
        } else {
            if (speechRecognitionController.isAvailable()) {
                startSpeechAnalysis()
            } else {
                startAnalysis()
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            historyRepository.clearAll()
        }
        _uiState.update { current ->
            current.copy(history = emptyList())
        }
    }

    fun toggleHistoryUserDetected(entryId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentEntry = _uiState.value.history.find { it.id == entryId } ?: return@launch
            val newValue = !currentEntry.userDetected
            historyRepository.markAsUserDetected(entryId, newValue)
            _uiState.update { cur ->
                cur.copy(history = cur.history.map { if (it.id == entryId) it.copy(userDetected = newValue) else it })
            }
        }
    }

    fun resetSession() {
        sessionToken.incrementAndGet()
        timerJob?.cancel()
        timerJob = null
        speechRecognitionController.stopListening()
        audioRecorder.stopRecording()
        usingSpeechRecognition = false
        lastTranscriptProcessed = ""
        speechTranscriptLog = ""
        analysisInFlight.set(false)
        lastAnalysisAt = 0L
        sessionAccumulatedMs = 0L
        currentRecordingStartMs = null
        synchronized(bufferLock) {
            windowBuffer.clear()
        }

        // Also clear persisted history so reset truly restarts the app state
        viewModelScope.launch(Dispatchers.IO) {
            try {
                historyRepository.clearAll()
            } catch (_: Exception) {
                // ignore persistence errors during reset
            }
        }

        _uiState.update { current ->
            current.copy(
                isRecording = false,
                score = 0f,
                scoreLabel = "Analyse en attente",
                recognizedText = "",
                lastSpokenWord = "",
                statusTitle = "Session reinitialisee",
                statusSubtitle = "Appuie sur Demarrer pour lancer une nouvelle analyse.",
                liveLevel = 0f,
                sessionElapsedText = "00:00",
                analysisCount = 0,
                averageScore = 0f,
                bestScore = 0f,
                metrics = emptyList(),
                errorMessage = null,
                analysisMode = if (speechRecognitionController.isAvailable()) {
                    AnalysisMode.DEMO
                } else {
                    detector.status.mode
                },
                detectorReady = speechRecognitionController.isAvailable() || detector.status.ready,
                detectorMessage = if (speechRecognitionController.isAvailable()) {
                    "Reconnaissance vocale locale prete."
                } else {
                    detector.status.message
                },
                history = emptyList()
            )
        }
    }

    fun toggleRecognizedDisplayMode() {
        _uiState.update { current ->
            current.copy(displayWordsAsChips = !current.displayWordsAsChips)
        }
    }

    fun buildShareReport(): String {
        val state = _uiState.value
        val modeLabel = when (state.analysisMode) {
            AnalysisMode.MODEL -> "Model"
            AnalysisMode.DEMO -> "Local"
        }
        val latestVerdict = normalizedScoreLabel(state.scoreLabel)

        return buildString {
            appendLine("Rapport de session Mensonge Detector")
            appendLine("Mode: $modeLabel")
            appendLine("Enregistrement: ${if (state.isRecording) "Actif" else "En pause"}")
            appendLine("Seuil: ${percentLabel(state.threshold)}")
            appendLine("Duree: ${state.sessionElapsedText}")
            appendLine("Analyses: ${state.analysisCount}")
            appendLine("Score moyen: ${percentLabel(state.averageScore)}")
            appendLine("Meilleur score: ${percentLabel(state.bestScore)}")
            appendLine("Verdict: $latestVerdict")
            appendLine("Etat: ${state.statusTitle}")
            appendLine("Details: ${state.statusSubtitle}")
            if (state.recognizedText.isNotBlank()) {
                appendLine("Texte reconnu: ${state.recognizedText}")
            }

            if (state.history.isNotEmpty()) {
                appendLine()
                appendLine("Resultats recents:")
                state.history.forEach { entry ->
                    val entryMode = when (entry.mode) {
                        AnalysisMode.MODEL -> "Model"
                        AnalysisMode.DEMO -> "Local"
                    }
                    val transcriptSuffix = if (entry.transcriptPreview.isNotBlank()) {
                        " | ${entry.transcriptPreview}"
                    } else {
                        ""
                    }
                    appendLine(
                        "- ${entry.timestampLabel} | ${entry.label} | ${percentLabel(entry.score)} | $entryMode$transcriptSuffix"
                    )
                }
            }
        }
    }

    private fun startSpeechAnalysis() {
        val token = sessionToken.incrementAndGet()
        usingSpeechRecognition = true
        lastTranscriptProcessed = ""
        speechTranscriptLog = ""
        lastAnalysisAt = 0L
        analysisInFlight.set(false)

        synchronized(bufferLock) {
            windowBuffer.clear()
        }

        _uiState.update { current ->
            current.copy(
                statusTitle = "Ecoute vocale en cours",
                statusSubtitle = "Parle normalement, l'app analyse la coherence du texte.",
                scoreLabel = "Analyse en cours",
                recognizedText = "",
                liveLevel = 0f,
                errorMessage = null,
                detectorReady = true,
                detectorMessage = "Reconnaissance vocale locale active.",
                analysisMode = AnalysisMode.DEMO
            )
        }

        currentRecordingStartMs = System.currentTimeMillis()
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && sessionToken.get() == token) {
                updateElapsedText()
                delay(1000)
            }
        }

        val started = startSpeechListening(token)

        if (!started) {
            usingSpeechRecognition = false
            startAnalysis()
            return
        }

        _uiState.update { current ->
            current.copy(
                isRecording = true,
                sessionElapsedText = formatElapsed(totalElapsedMs()),
                errorMessage = null
            )
        }
    }

    private fun startAnalysis() {
        val token = sessionToken.incrementAndGet()
        usingSpeechRecognition = false
        lastTranscriptProcessed = ""
        speechTranscriptLog = ""
        val resumeSession = sessionAccumulatedMs > 0L || _uiState.value.analysisCount > 0
        lastAnalysisAt = 0L
        analysisInFlight.set(false)

        synchronized(bufferLock) {
            windowBuffer.clear()
        }

        _uiState.update { current ->
            current.copy(
                statusTitle = if (resumeSession) "Reprise de l'analyse" else "Ecoute en direct",
                statusSubtitle = "Capture audio et analyse en temps reel.",
                scoreLabel = "Analyse en cours",
                recognizedText = "",
                errorMessage = null,
                detectorReady = detector.status.ready,
                detectorMessage = detector.status.message,
                analysisMode = detector.status.mode
            )
        }

        val started = audioRecorder.startRecording(
            onDataReceived = { audioData ->
                processAudioChunk(token, audioData)
            },
            onError = { message ->
                if (sessionToken.get() == token) {
                    _uiState.update { current ->
                        current.copy(
                            errorMessage = message,
                            statusTitle = "Erreur d'enregistrement",
                            statusSubtitle = message
                        )
                    }
                }
            }
        )

        if (!started) {
            _uiState.update { current ->
                current.copy(
                    isRecording = false,
                    statusTitle = "Demarrage echoue",
                    statusSubtitle = "Verifie l'autorisation micro puis reessaie.",
                    errorMessage = "Impossible de demarrer la capture audio."
                )
            }
            return
        }

        currentRecordingStartMs = System.currentTimeMillis()
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive && sessionToken.get() == token) {
                updateElapsedText()
                delay(1000)
            }
        }

        _uiState.update { current ->
            current.copy(
                isRecording = true,
                sessionElapsedText = formatElapsed(totalElapsedMs()),
                errorMessage = null
            )
        }
    }

    private fun stopAnalysis() {
        timerJob?.cancel()
        timerJob = null
        if (usingSpeechRecognition) {
            speechRecognitionController.stopListening()
        } else {
            audioRecorder.stopRecording()
        }
        usingSpeechRecognition = false

        currentRecordingStartMs?.let { startedAt ->
            sessionAccumulatedMs += (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
            currentRecordingStartMs = null
        }

        _uiState.update { current ->
            val finalText = if (speechTranscriptLog.isNotBlank()) {
                speechTranscriptLog.trim()
            } else {
                current.recognizedText
            }
            val lastWord = finalText.trim().split(Regex("\\s+")).lastOrNull().orEmpty()

            current.copy(
                isRecording = false,
                sessionElapsedText = formatElapsed(sessionAccumulatedMs),
                statusTitle = "En pause",
                statusSubtitle = "Appuie sur Demarrer pour reprendre l'analyse en direct.",
                scoreLabel = normalizedScoreLabel(current.scoreLabel),
                recognizedText = finalText,
                lastSpokenWord = lastWord
            )
        }
    }

    private fun processAudioChunk(token: Long, audioData: ShortArray) {
        if (token != sessionToken.get()) return

        val chunkLevel = extractor.chunkRms(audioData)
        val snapshot = synchronized(bufferLock) {
            windowBuffer.append(audioData)
            if (windowBuffer.currentSize() < MIN_WINDOW_SAMPLES) {
                null
            } else {
                windowBuffer.snapshot()
            }
        }

        _uiState.update { current ->
            current.copy(
                liveLevel = chunkLevel,
                sessionElapsedText = formatElapsed(totalElapsedMs()),
                statusSubtitle = if (current.isRecording) {
                    "Niveau micro ${percentLabel(chunkLevel)} | ${current.detectorMessage}"
                } else {
                    current.statusSubtitle
                }
            )
        }

        if (snapshot == null) return

        val now = System.currentTimeMillis()
        if (now - lastAnalysisAt < ANALYSIS_INTERVAL_MS) return
        if (!analysisInFlight.compareAndSet(false, true)) return
        lastAnalysisAt = now
        val threshold = _uiState.value.threshold

        viewModelScope.launch(Dispatchers.Default) {
            try {
                val featureSet = extractor.extract(snapshot)
                val detection = detector.analyze(featureSet.vector, threshold)
                val timestamp = synchronized(timeFormat) {
                    timeFormat.format(Date())
                }

                if (token != sessionToken.get()) return@launch
                applyAnalysisResult(detection, featureSet, timestamp)
            } finally {
                analysisInFlight.set(false)
            }
        }
    }

    private fun updateSpeechPreview(transcript: String) {
        val previewTranscript = composeSpeechTranscript(transcript)
        val snapshot = speechVerdictEngine.inspect(previewTranscript)
        _uiState.update { current ->
            current.copy(
                recognizedText = previewTranscript,
                liveLevel = snapshot.coherenceScore,
                score = snapshot.coherenceScore,
                scoreLabel = if (transcript.isBlank()) {
                    "Analyse en cours"
                } else {
                    current.scoreLabel
                },
                statusSubtitle = if (transcript.isBlank()) {
                    current.statusSubtitle
                } else {
                    "Texte reconnu: ${previewTranscript.take(96)}"
                },
                errorMessage = null,
                metrics = buildTextMetrics(snapshot)
            )
        }
    }

    private fun processSpeechTranscript(token: Long, transcript: String) {
        if (token != sessionToken.get()) return
        val trimmed = transcript.trim()
        if (trimmed.isBlank()) {
            if (_uiState.value.isRecording && usingSpeechRecognition) {
                scheduleSpeechRestart(token)
            }
            return
        }
        if (trimmed == lastTranscriptProcessed) return

        lastTranscriptProcessed = trimmed
        appendSpeechTranscript(trimmed)
        val threshold = _uiState.value.threshold
        val textDetection = speechVerdictEngine.analyze(trimmed, threshold)
        val timestamp = synchronized(timeFormat) {
            timeFormat.format(Date())
        }

        // Try to grab a recent audio snapshot to combine audio+text signals
        val audioSnapshot = synchronized(bufferLock) {
            if (windowBuffer.currentSize() >= MIN_WINDOW_SAMPLES) windowBuffer.snapshot() else null
        }

        if (audioSnapshot == null) {
            // No audio features available, fall back to text-only verdict
            applySpeechAnalysisResult(textDetection, timestamp, speechTranscriptLog.trim())
        } else {
            // Extract features and run audio model in background, then fuse results
            viewModelScope.launch(Dispatchers.Default) {
                try {
                    val featureSet = extractor.extract(audioSnapshot)

                    // If remote AI is enabled and configured, prefer remote inference
                    val remoteEndpoint = settingsStore.loadRemoteEndpoint()
                    val useRemote = settingsStore.loadUseRemote() && remoteEndpoint.isNotBlank()
                    if (useRemote) {
                        try {
                            val apiKey = settingsStore.loadRemoteApiKey().takeIf { it.isNotBlank() }
                            val client = RemoteInferenceClient(remoteEndpoint, apiKey)
                            val remoteDetection = client.infer(trimmed, featureSet.vector, threshold)
                            if (remoteDetection != null) {
                                val finalDetection = remoteDetection.copy(sourceText = trimmed, textStats = textDetection.textStats)
                                if (token != sessionToken.get()) return@launch
                                applySpeechAnalysisResult(finalDetection, timestamp, speechTranscriptLog.trim())
                                return@launch
                            }
                        } catch (_: Exception) {
                            // fall through to local fusion
                        }
                    }

                    val audioDetection = detector.analyze(featureSet.vector, threshold)

                    // Fuse text and audio scores (weighted average)
                    val textWeight = 0.65f
                    val audioWeight = 0.35f
                    val combinedScore = (
                        textDetection.score * textWeight + audioDetection.score * audioWeight
                    ).coerceIn(0f, 1f)

                    val isLie = combinedScore >= threshold
                    val label = if (isLie) "Faux" else "Vrai"
                    val subtitle = "Fusion texte+audio — texte:${"%.2f".format(textDetection.score)} audio:${"%.2f".format(audioDetection.score)}"

                    val combinedDetection = DetectionResult(
                        score = combinedScore,
                        label = label,
                        subtitle = subtitle,
                        isLie = isLie,
                        mode = if (detector.status.ready) AnalysisMode.MODEL else AnalysisMode.DEMO,
                        sourceText = trimmed,
                        textStats = textDetection.textStats
                    )

                    if (token != sessionToken.get()) return@launch
                    applySpeechAnalysisResult(combinedDetection, timestamp, speechTranscriptLog.trim())
                } catch (ex: Exception) {
                    // On error, fallback to text-only
                    if (token != sessionToken.get()) return@launch
                    applySpeechAnalysisResult(textDetection, timestamp, speechTranscriptLog.trim())
                }
            }
        }
        if (sessionToken.get() == token && _uiState.value.isRecording && usingSpeechRecognition) {
            scheduleSpeechRestart(token)
        }
    }

    private fun applyAnalysisResult(
        detection: DetectionResult,
        featureSet: AudioFeatureSet,
        timestamp: String
    ) {
        val historyEntry = HistoryEntry(
            timestampLabel = timestamp,
            label = detection.label,
            score = detection.score,
            mode = detection.mode,
            transcriptPreview = previewTranscript(detection.sourceText),
            transcriptFull = detection.sourceText
        )

        val lastWord = detection.sourceText.trim().split(Regex("\\s+"))
            .lastOrNull().orEmpty()

        _uiState.update { current ->
            val updatedMetrics = buildMetrics(featureSet)
            val newCount = current.analysisCount + 1
            val newAverage = if (newCount == 1) {
                detection.score
            } else {
                ((current.averageScore * current.analysisCount) + detection.score) / newCount
            }
            val newBest = max(current.bestScore, detection.score)

            current.copy(
                detectorReady = detector.status.ready,
                detectorMessage = detector.status.message,
                analysisMode = detection.mode,
                score = detection.score.coerceIn(0f, 1f),
                scoreLabel = detection.label,
                recognizedText = detection.sourceText,
                lastSpokenWord = lastWord,
                statusTitle = if (detection.label == "Vrai") "Signal stable" else "Signal suspect",
                statusSubtitle = detection.subtitle,
                metrics = updatedMetrics,
                latestMetrics = featureSet.metrics,
                analysisCount = newCount,
                averageScore = newAverage.coerceIn(0f, 1f),
                bestScore = newBest.coerceIn(0f, 1f),
                history = (listOf(historyEntry) + current.history).take(HISTORY_LIMIT)
            )
        }

        if (detection.isLie) {
            notificationHelper.showNotification("Suspicion de mensonge", "Un signal suspect a été détecté dans l'analyse audio.")
        }

        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = historyRepository.save(historyEntry)
            if (insertedId > 0L) {
                _uiState.update { current ->
                    val updated = current.history.mapIndexed { idx, he ->
                        if (idx == 0) he.copy(id = insertedId) else he
                    }
                    current.copy(history = updated)
                }
            }
        }
    }

    private fun applySpeechAnalysisResult(
        detection: DetectionResult,
        timestamp: String,
        recognizedTranscript: String
    ) {
        val historyEntry = HistoryEntry(
            timestampLabel = timestamp,
            label = detection.label,
            score = detection.score,
            mode = detection.mode,
            transcriptPreview = previewTranscript(recognizedTranscript),
            transcriptFull = recognizedTranscript
        )

        val lastWord = recognizedTranscript.trim().split(Regex("\\s+"))
            .lastOrNull().orEmpty()

        _uiState.update { current ->
            val updatedMetrics = buildTextMetrics(detection.textStats)
            val newCount = current.analysisCount + 1
            val newAverage = if (newCount == 1) {
                detection.score
            } else {
                ((current.averageScore * current.analysisCount) + detection.score) / newCount
            }
            val newBest = max(current.bestScore, detection.score)

            current.copy(
                detectorReady = true,
                detectorMessage = "Reconnaissance vocale locale active.",
                analysisMode = detection.mode,
                score = detection.score.coerceIn(0f, 1f),
                scoreLabel = detection.label,
                recognizedText = recognizedTranscript,
                lastSpokenWord = lastWord,
                statusTitle = if (detection.label == "Vrai") {
                    "Phrase coherente"
                } else {
                    "Phrase incoherente"
                },
                statusSubtitle = detection.subtitle,
                errorMessage = null,
                metrics = updatedMetrics,
                analysisCount = newCount,
                averageScore = newAverage.coerceIn(0f, 1f),
                bestScore = newBest.coerceIn(0f, 1f),
                history = (listOf(historyEntry) + current.history).take(HISTORY_LIMIT)
            )
        }

        if (detection.isLie) {
            notificationHelper.showNotification("Incohérence détectée", "Le texte analysé semble suspect ou incohérent.")
        }

        viewModelScope.launch(Dispatchers.IO) {
            val insertedId = historyRepository.save(historyEntry)
            if (insertedId > 0L) {
                _uiState.update { current ->
                    val updated = current.history.mapIndexed { idx, he ->
                        if (idx == 0) he.copy(id = insertedId) else he
                    }
                    current.copy(history = updated)
                }
            }
        }
    }

    private fun startSpeechListening(token: Long): Boolean {
        return speechRecognitionController.startListening(
            onPartialResult = { transcript ->
                if (sessionToken.get() == token) {
                    updateSpeechPreview(transcript)
                }
            },
            onFinalResult = { transcript ->
                if (sessionToken.get() == token) {
                    processSpeechTranscript(token, transcript)
                }
            },
            onError = { message ->
                if (sessionToken.get() == token) {
                    _uiState.update { current ->
                        current.copy(
                            errorMessage = message,
                            statusTitle = "Erreur de reconnaissance",
                            statusSubtitle = message
                        )
                    }
                    if (_uiState.value.isRecording && usingSpeechRecognition && isBenignSpeechError(message)) {
                        scheduleSpeechRestart(token)
                    }
                }
            }
        )
    }

    private fun scheduleSpeechRestart(token: Long) {
        viewModelScope.launch {
            delay(250)
            if (token != sessionToken.get()) return@launch
            if (!_uiState.value.isRecording || !usingSpeechRecognition) return@launch
            lastTranscriptProcessed = ""
            _uiState.update { current ->
                current.copy(errorMessage = null)
            }
            startSpeechListening(token)
        }
    }

    private fun composeSpeechTranscript(partialTranscript: String = ""): String {
        val finalTranscript = speechTranscriptLog.trim()
        val partial = partialTranscript.trim().replace(Regex("\\s+"), " ")

        return when {
            finalTranscript.isBlank() -> partial
            partial.isBlank() -> finalTranscript
            else -> "$finalTranscript $partial".trim()
        }
    }

    private fun appendSpeechTranscript(fragment: String) {
        val cleaned = fragment.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return

        speechTranscriptLog = if (speechTranscriptLog.isBlank()) {
            cleaned
        } else {
            "${speechTranscriptLog.trim()} $cleaned"
        }
    }

    private fun isBenignSpeechError(message: String): Boolean {
        return message.contains("Aucun mot reconnu") ||
            message.contains("Aucune parole detectee") ||
            message.contains("Delai reseau depasse")
    }

    private fun buildMetrics(featureSet: AudioFeatureSet): List<MetricCardData> {
        val metrics = featureSet.metrics
        return listOf(
            MetricCardData("RMS", percentLabel(metrics.rms), "Signal power"),
            MetricCardData("Peak", percentLabel(metrics.peak), "Max amplitude"),
            MetricCardData("ZCR", percentLabel(metrics.zeroCrossingRate), "Speech activity"),
            MetricCardData("Range", percentLabel(metrics.dynamicRange), "Dynamic range"),
            MetricCardData("Crest", decimalLabel(metrics.crestFactor), "Peak over RMS"),
            MetricCardData("Clipping", percentLabel(metrics.clippingRatio), "Near saturation")
        )
    }

    private fun buildTextMetrics(snapshot: com.deceptiondetector.ml.TextAnalysisSnapshot): List<MetricCardData> {
        return listOf(
            MetricCardData("Mots", snapshot.wordCount.toString(), "Mots reconnaissables"),
            MetricCardData("Unicite", percentLabel(snapshot.uniqueWordRatio), "Diversite lexicale"),
            MetricCardData("Positifs", snapshot.positiveWordCount.toString(), "Mots encourageants"),
            MetricCardData("Bruit", percentLabel(snapshot.nonsenseRatio), "Mots brouillons"),
            MetricCardData("Longueur", decimalLabel(snapshot.averageWordLength), "Longueur moyenne"),
            MetricCardData("Score", percentLabel(snapshot.coherenceScore), "Coherence globale")
        )
    }

    private fun previewTranscript(text: String): String {
        return text.trim().replace(Regex("\\s+"), " ").take(120)
    }

    private fun updateElapsedText() {
        _uiState.update { current ->
            current.copy(sessionElapsedText = formatElapsed(totalElapsedMs()))
        }
    }

    private fun totalElapsedMs(): Long {
        val currentStart = currentRecordingStartMs
        return if (currentStart != null) {
            sessionAccumulatedMs + (System.currentTimeMillis() - currentStart)
        } else {
            sessionAccumulatedMs
        }
    }

    private fun formatElapsed(totalMs: Long): String {
        val totalSeconds = totalMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return if (hours > 0L) {
            String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }
    }

    private fun percentLabel(value: Float): String {
        return String.format(Locale.getDefault(), "%.0f%%", value.coerceIn(0f, 1f) * 100f)
    }

    private fun decimalLabel(value: Float): String {
        return String.format(Locale.getDefault(), "%.2f", value)
    }

    private fun normalizedScoreLabel(label: String): String {
        return if (label == "Vrai" || label == "Faux") {
            label
        } else {
            "Analyse en attente"
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        speechRecognitionController.close()
        audioRecorder.stopRecording()
        detector.close()
        historyRepository.close()
    }

    private companion object {
        const val WINDOW_SIZE = 16_000
        const val MIN_WINDOW_SAMPLES = 8_000
        const val ANALYSIS_INTERVAL_MS = 350L
        const val HISTORY_LIMIT = 5
        const val DEFAULT_THRESHOLD = 0.40f
        const val MIN_THRESHOLD = 0.35f
        const val MAX_THRESHOLD = 0.95f
    }
}
