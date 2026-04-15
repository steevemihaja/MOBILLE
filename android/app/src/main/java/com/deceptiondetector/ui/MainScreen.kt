package com.deceptiondetector.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
// using simple remember for dialog state; avoid saveable import compatibility issues
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.AlertDialog
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deceptiondetector.ml.AnalysisMode
import com.deceptiondetector.viewmodel.HistoryEntry
import com.deceptiondetector.viewmodel.MainUiState
import com.deceptiondetector.viewmodel.MainViewModel
import com.deceptiondetector.viewmodel.MetricCardData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onShareReport: (String) -> Unit,
    onCopyReport: (String) -> Unit,
    onExportReport: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    val animatedScore by animateFloatAsState(targetValue = uiState.score, label = "score")
    val scoreColor = when {
        !uiState.microphoneGranted -> MaterialTheme.colorScheme.outline
        uiState.scoreLabel == "Vrai" -> MaterialTheme.colorScheme.primary
        uiState.scoreLabel == "Faux" -> MaterialTheme.colorScheme.error
        uiState.isRecording -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val verdictColor = when (uiState.scoreLabel) {
        "Vrai" -> MaterialTheme.colorScheme.primary
        "Faux" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val backgroundBrush = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                MaterialTheme.colorScheme.background,
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            )
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Mensonge Detector",
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "Analyse vocale en direct",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    // Place the small mode badge on the left to avoid overlapping the centered title
                    ModeBadge(mode = uiState.analysisMode, isRecording = uiState.isRecording)
                },
                actions = {
                    AssistChip(
                        onClick = { showSettings = true },
                        label = { Text(text = "Paramètres") },
                        colors = AssistChipDefaults.assistChipColors()
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundBrush)
                .padding(paddingValues)
        ) {
            DecorativeGlow(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 32.dp, end = 12.dp)
            )
            DecorativeGlow(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = 72.dp, start = 12.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!uiState.microphoneGranted) {
                    InfoCard(
                        title = "Permission micro requise",
                        message = "Autorise le micro pour commencer l'analyse en direct.",
                        accent = MaterialTheme.colorScheme.secondary
                    )
                }

                StatusCard(
                    state = uiState,
                    animatedScore = animatedScore,
                    scoreColor = scoreColor,
                    verdictColor = verdictColor
                )

                ActionSection(
                    uiState = uiState,
                    onPrimaryAction = viewModel::toggleRecording,
                    onShareReport = { onShareReport(viewModel.buildShareReport()) },
                    onCopyReport = { onCopyReport(viewModel.buildShareReport()) },
                    onExportReport = { onExportReport(viewModel.buildShareReport()) },
                    onResetSession = viewModel::resetSession
                )

                ThresholdSection(
                    threshold = uiState.threshold,
                    isRecording = uiState.isRecording,
                    onThresholdChange = viewModel::setThreshold
                )

                SessionStatsSection(state = uiState)

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    tonalElevation = 2.dp,
                    shadowElevation = 0.dp
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SectionHeader(
                                    title = "Texte reconnu",
                                    subtitle = "La phrase transcrite apparait pendant l'enregistrement."
                                )
                            }

                            AssistChip(
                                onClick = { viewModel.toggleRecognizedDisplayMode() },
                                label = {
                                    Text(
                                        text = if (uiState.displayWordsAsChips) "Afficher: Mots" else "Afficher: Phrase"
                                    )
                                },
                                colors = AssistChipDefaults.assistChipColors()
                            )
                        }

                        LinearProgressIndicator(
                            progress = uiState.liveLevel.coerceIn(0f, 1f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = scoreColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        // Display as full phrase or word-by-word chips depending on mode
                        if (uiState.displayWordsAsChips) {
                            val words = if (uiState.recognizedText.isBlank()) {
                                emptyList()
                            } else {
                                uiState.recognizedText.trim().split(Regex("\\s+"))
                            }

                            if (words.isEmpty()) {
                                Text(
                                    text = if (uiState.isRecording) {
                                        "En attente de transcription..."
                                    } else {
                                        "Aucune transcription disponible."
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (word in words) {
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(text = word) },
                                            colors = AssistChipDefaults.assistChipColors()
                                        )
                                    }
                                }
                            }
                        } else {
                            Text(
                                text = if (uiState.recognizedText.isNotBlank()) {
                                    uiState.recognizedText
                                } else {
                                    if (uiState.isRecording) {
                                        "En attente de transcription..."
                                    } else {
                                        "Aucune transcription disponible."
                                    }
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (uiState.lastSpokenWord.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Dernier mot détecté: ${uiState.lastSpokenWord}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (showSettings) {
                            var endpoint by remember { mutableStateOf(uiState.remoteEndpoint) }
                            var apiKey by remember { mutableStateOf(viewModel.getRemoteApiKey()) }
                            var useRemote by remember { mutableStateOf(uiState.useRemoteAI) }

                            AlertDialog(
                                onDismissRequest = { showSettings = false },
                                title = { Text(text = "Paramètres AI distant") },
                                text = {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = endpoint,
                                            onValueChange = { endpoint = it },
                                            label = { Text("Endpoint (ex: http://host:8000/infer)") },
                                            singleLine = true
                                        )
                                        OutlinedTextField(
                                            value = apiKey,
                                            onValueChange = { apiKey = it },
                                            label = { Text("Clé API (optionnelle)") },
                                            singleLine = true
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(text = "Utiliser AI distant", modifier = Modifier.weight(1f))
                                            Switch(checked = useRemote, onCheckedChange = { useRemote = it })
                                        }
                                    }
                                },
                                confirmButton = {
                                    Button(onClick = {
                                        viewModel.setRemoteEndpoint(endpoint.trim())
                                        viewModel.setRemoteApiKey(apiKey.trim())
                                        viewModel.setUseRemoteAI(useRemote)
                                        showSettings = false
                                    }) {
                                        Text("Enregistrer")
                                    }
                                },
                                dismissButton = {
                                    OutlinedButton(onClick = { showSettings = false }) {
                                        Text("Annuler")
                                    }
                                }
                            )
                        }
                    }
                }

                MetricsSection(metrics = uiState.metrics)
                HistorySection(history = uiState.history, onToggleUserDetected = viewModel::toggleHistoryUserDetected)

                if (uiState.detectorMessage.isNotBlank()) {
                    InfoCard(
                        title = if (uiState.detectorMessage.contains("Reconnaissance vocale")) {
                            "Reconnaissance vocale"
                        } else if (uiState.detectorReady) {
                            "Moteur local"
                        } else {
                            "Mode local"
                        },
                        message = uiState.detectorMessage,
                        accent = if (uiState.detectorReady) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.secondary
                        }
                    )
                }

                uiState.errorMessage?.let {
                    InfoCard(
                        title = "Alerte",
                        message = it,
                        accent = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun StatusCard(
    state: MainUiState,
    animatedScore: Float,
    scoreColor: Color,
    verdictColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        tonalElevation = 4.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ModeBadge(mode = state.analysisMode, isRecording = state.isRecording)
                ThresholdBadge(threshold = state.threshold)
            }

            Box(
                modifier = Modifier.size(220.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    progress = animatedScore.coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize(),
                    strokeWidth = 10.dp,
                    color = scoreColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = percentText(animatedScore),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = state.scoreLabel,
                        color = verdictColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 22.sp
                    )
                }
            }

            Text(
                text = state.statusTitle,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )

            Text(
                text = state.statusSubtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Text(
                text = "Session ${state.sessionElapsedText} | ${state.analysisCount} analyses",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ThresholdSection(
    threshold: Float,
    isRecording: Boolean,
    onThresholdChange: (Float) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "Sensibilite",
                subtitle = "Ajuste le seuil entre plus strict et plus souple."
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Seuil actuel",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = percentText(threshold),
                    fontWeight = FontWeight.SemiBold
                )
            }

            Slider(
                value = threshold,
                onValueChange = onThresholdChange,
                valueRange = 0.35f..0.95f,
                steps = 11
            )

            Text(
                text = if (isRecording) {
                    "Le nouveau seuil est applique immediatement pendant l'analyse."
                } else {
                    "Commence l'analyse pour tester ce seuil en temps reel."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )

            Text(
                text = "Le seuil est memorise automatiquement sur cet appareil.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun SessionStatsSection(state: MainUiState) {
    val stats = listOf(
        StatCardData("Duree", state.sessionElapsedText, "Session active"),
        StatCardData("Analyses", state.analysisCount.toString(), "Fenetres traitees"),
        StatCardData("Moyenne", percentText(state.averageScore), "Score moyen"),
        StatCardData("Meilleur", percentText(state.bestScore), "Pic de session")
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "Statistiques",
                subtitle = "Suivi de la session courante pour mieux comprendre le signal."
            )

            stats.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { stat ->
                        SessionStatCard(
                            stat = stat,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionStatCard(
    stat: StatCardData,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = stat.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Text(
                text = stat.value,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stat.hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun MetricsSection(metrics: List<MetricCardData>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "Metriques",
                subtitle = "Principaux indicateurs de l'analyse en cours."
            )

            if (metrics.isEmpty()) {
                Text(
                    text = "Aucune mesure disponible pour le moment.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                metrics.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { metric ->
                            MetricCard(
                                metric = metric,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (rowItems.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(
    metric: MetricCardData,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = metric.label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            Text(
                text = metric.value,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = metric.hint,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun HistorySection(history: List<HistoryEntry>, onToggleUserDetected: (Long) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHeader(
                title = "Historique",
                subtitle = "Dernieres analyses sauvegardees localement."
            )

            if (history.isEmpty()) {
                Text(
                    text = "Les resultats apparaitront ici pendant l'analyse.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                history.forEach { entry ->
                    HistoryCard(entry = entry, onToggleUserDetected = onToggleUserDetected)
                }
            }
        }
    }
}

@Composable
private fun HistoryCard(entry: HistoryEntry, onToggleUserDetected: (Long) -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                // Show label with color indicating truthfulness
                Text(
                    text = entry.label,
                    fontWeight = FontWeight.SemiBold,
                    color = when (entry.label) {
                        "Vrai" -> MaterialTheme.colorScheme.primary
                        "Faux" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                )

                Text(
                    text = entry.timestampLabel,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )

                // Prefer full transcript when available
                val displayTranscript = if (entry.transcriptFull.isNotBlank()) entry.transcriptFull else entry.transcriptPreview
                if (displayTranscript.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = displayTranscript,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    )
                }

                // If the user marked this item as detected, show the captured phrase
                if (entry.userDetected) {
                    val markedText = if (entry.transcriptFull.isNotBlank()) entry.transcriptFull else entry.transcriptPreview
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Marqué comme détecté: " + markedText,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = percentText(entry.score),
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when (entry.mode) {
                        AnalysisMode.MODEL -> "Model"
                        AnalysisMode.DEMO -> "Local"
                    },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )

                // Offer a small action to toggle user-detected flag when we have a DB id
                if (entry.id != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(onClick = { onToggleUserDetected(entry.id) }) {
                        Text(text = if (entry.userDetected) "Annuler marquage" else "Marquer comme détecté")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionSection(
    uiState: MainUiState,
    onPrimaryAction: () -> Unit,
    onShareReport: () -> Unit,
    onCopyReport: () -> Unit,
    onExportReport: () -> Unit,
    onResetSession: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
        tonalElevation = 2.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "Actions",
                subtitle = "Controle la session, partage, copie ou exporte un resume."
            )

            Button(
                onClick = onPrimaryAction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.isRecording) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            ) {
                Text(
                    text = if (uiState.isRecording) {
                        "Arreter l'analyse"
                    } else {
                        "Demarrer l'analyse"
                    }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onShareReport,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text("Partager")
                }

                OutlinedButton(
                    onClick = onCopyReport,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text("Copier")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onExportReport,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text("Exporter")
                }

                OutlinedButton(
                    onClick = onResetSession,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                ) {
                    Text("Reinitialiser")
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ModeBadge(
    mode: AnalysisMode,
    isRecording: Boolean
) {
    AssistChip(
        onClick = { },
        enabled = false,
        label = {
            Text(
                text = when {
                    isRecording -> "LIVE"
                    mode == AnalysisMode.MODEL -> "MODEL"
                    else -> "LOCAL"
                }
            )
        },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = when {
                isRecording -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                mode == AnalysisMode.MODEL -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f)
                else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
            },
            disabledLabelColor = when {
                isRecording -> MaterialTheme.colorScheme.primary
                mode == AnalysisMode.MODEL -> MaterialTheme.colorScheme.tertiary
                else -> MaterialTheme.colorScheme.secondary
            }
        )
    )
}

@Composable
private fun ThresholdBadge(threshold: Float) {
    AssistChip(
        onClick = { },
        enabled = false,
        label = { Text("Seuil ${percentText(threshold)}") },
        colors = AssistChipDefaults.assistChipColors(
            disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
            disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    )
}

@Composable
private fun InfoCard(
    title: String,
    message: String,
    accent: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = accent.copy(alpha = 0.12f),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                color = accent,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = message,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DecorativeGlow(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(180.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f))
    )
}

private data class StatCardData(
    val label: String,
    val value: String,
    val hint: String
)

private fun percentText(value: Float): String {
    return String.format("%.0f%%", value.coerceIn(0f, 1f) * 100f)
}
