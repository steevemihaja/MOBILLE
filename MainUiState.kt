package com.deceptiondetector.viewmodel

import com.deceptiondetector.ml.AnalysisMode

data class MainUiState(
    val score: Float = 0f,
    val threshold: Float = 0.80f,
    val isRecording: Boolean = false,
    val microphoneGranted: Boolean = true,
    val analysisMode: AnalysisMode = AnalysisMode.DEMO,
    val liveLevel: Float = 0f,
    val statusTitle: String = "Prêt à l'analyse",
    val statusSubtitle: String = "Appuyez sur démarrer pour écouter",
    val sessionElapsedText: String = "00:00",
    val analysisCount: Int = 0,
    val averageScore: Float = 0f,
    val bestScore: Float = 0f,
    val metrics: List<MetricCardData> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val detectorReady: Boolean = false,
    val detectorMessage: String = "",
    val errorMessage: String? = null
)

data class MetricCardData(
    val label: String,
    val value: String,
    val hint: String
)

data class HistoryEntry(
    val id: Long = 0,
    val label: String,
    val timestampLabel: String,
    val score: Float,
    val mode: AnalysisMode
)