package com.deceptiondetector.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.deceptiondetector.audio.AudioRecorder
import com.deceptiondetector.ml.AnalysisMode
import com.deceptiondetector.ml.DeceptionDetector
import com.deceptiondetector.utils.AppSettingsStore
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.*

class MainViewModel(
    private val audioRecorder: AudioRecorder,
    private val detector: DeceptionDetector,
    private val settingsStore: AppSettingsStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var startTime = 0L

    init {
        _uiState.update { it.copy(
            detectorReady = detector.isReady,
            analysisMode = if (detector.isReady) AnalysisMode.MODEL else AnalysisMode.DEMO,
            detectorMessage = if (detector.isReady) "Modèle IA chargé en local" else "Modèle non trouvé, mode démonstration actif"
        ) }
        
        // Observation du niveau audio en direct
        viewModelScope.launch {
            audioRecorder.amplitudeFlow.collect { level ->
                _uiState.update { it.copy(liveLevel = level) }
                if (_uiState.value.isRecording) {
                    processAnalysisFrame()
                }
            }
        }
    }

    fun toggleRecording() {
        val currentlyRecording = _uiState.value.isRecording
        if (currentlyRecording) {
            stopAnalysis()
        } else {
            startAnalysis()
        }
    }

    private fun startAnalysis() {
        audioRecorder.start()
        startTime = System.currentTimeMillis()
        _uiState.update { it.copy(isRecording = true, statusTitle = "Analyse en cours...") }
        startTimer()
    }

    private fun stopAnalysis() {
        audioRecorder.stop()
        timerJob?.cancel()
        _uiState.update { it.copy(isRecording = false, statusTitle = "Analyse terminée") }
    }

    private fun processAnalysisFrame() {
        // Simulation d'extraction de features (MFCC, Pitch, RMS)
        // Dans une version complète, ces données viennent de l'AudioRecorder
        val features = FloatArray(15) { (0..10).random().toFloat() / 10f }
        val resultScore = detector.analyze(features)

        _uiState.update { state ->
            val newCount = state.analysisCount + 1
            val newHistory = listOf(HistoryEntry(
                label = if (resultScore > state.threshold) "Suspicion" else "Sincère",
                timestampLabel = "T + ${state.sessionElapsedText}",
                score = resultScore,
                mode = state.analysisMode
            )) + state.history.take(9)

            state.copy(
                score = resultScore,
                analysisCount = newCount,
                history = newHistory,
                averageScore = (state.averageScore * state.analysisCount + resultScore) / newCount,
                bestScore = maxOf(state.bestScore, resultScore),
                statusSubtitle = if (resultScore > state.threshold) "Alerte de stress vocal" else "Signal stable"
            )
        }
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (isActive) {
                val elapsed = (System.currentTimeMillis() - startTime) / 1000
                val minutes = elapsed / 60
                val seconds = elapsed % 60
                _uiState.update { it.copy(sessionElapsedText = String.format("%02d:%02d", minutes, seconds)) }
                delay(1000)
            }
        }
    }

    fun setThreshold(value: Float) {
        _uiState.update { it.copy(threshold = value) }
    }

    fun resetSession() {
        _uiState.update { MainUiState(detectorReady = detector.isReady, analysisMode = _uiState.value.analysisMode) }
    }

    fun buildShareReport(): String {
        return "Rapport DeceptionDetector\nScore moyen: ${(_uiState.value.averageScore * 100).toInt()}%\nAnalyses: ${_uiState.value.analysisCount}"
    }
}