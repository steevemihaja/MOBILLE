package com.deceptiondetector.viewmodel

import com.deceptiondetector.ml.AnalysisMode
import com.deceptiondetector.ml.AudioMetrics

data class MetricCardData(
    val label: String,
    val value: String,
    val hint: String
)

data class HistoryEntry(
    val timestampLabel: String,
    val label: String,
    val score: Float,
    val mode: AnalysisMode,
    val transcriptPreview: String = "",
    val transcriptFull: String = ""
    ,
    val id: Long? = null,
    val userDetected: Boolean = false
)

data class MainUiState(
    val microphoneGranted: Boolean = false,
    val detectorReady: Boolean = false,
    val detectorMessage: String = "Analyseur en preparation...",
    val analysisMode: AnalysisMode = AnalysisMode.DEMO,
    val isRecording: Boolean = false,
    val threshold: Float = 0.40f,
    val statusTitle: String = "Pret",
    val statusSubtitle: String = "Autorise le micro pour demarrer.",
    val score: Float = 0f,
    val scoreLabel: String = "En attente de capture",
    val recognizedText: String = "",
    val lastSpokenWord: String = "",
    val displayWordsAsChips: Boolean = false,
    val remoteEndpoint: String = "",
    val useRemoteAI: Boolean = false,
    val liveLevel: Float = 0f,
    val sessionElapsedText: String = "00:00",
    val analysisCount: Int = 0,
    val averageScore: Float = 0f,
    val bestScore: Float = 0f,
    val metrics: List<MetricCardData> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val errorMessage: String? = null,
    val latestMetrics: AudioMetrics = AudioMetrics.EMPTY
)
