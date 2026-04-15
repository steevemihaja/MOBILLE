package com.deceptiondetector.ml

data class AudioMetrics(
    val rms: Float,
    val peak: Float,
    val meanAbsolute: Float,
    val zeroCrossingRate: Float,
    val variance: Float,
    val dynamicRange: Float,
    val crestFactor: Float,
    val clippingRatio: Float,
    val activityRatio: Float,
    val meanAbsDelta: Float,
    val skewness: Float,
    val kurtosis: Float
) {
    companion object {
        val EMPTY = AudioMetrics(
            rms = 0f,
            peak = 0f,
            meanAbsolute = 0f,
            zeroCrossingRate = 0f,
            variance = 0f,
            dynamicRange = 0f,
            crestFactor = 0f,
            clippingRatio = 0f,
            activityRatio = 0f,
            meanAbsDelta = 0f,
            skewness = 0f,
            kurtosis = 0f
        )
    }
}

data class AudioFeatureSet(
    val vector: FloatArray,
    val metrics: AudioMetrics
)

data class TextAnalysisSnapshot(
    val wordCount: Int,
    val uniqueWordRatio: Float,
    val positiveWordCount: Int,
    val connectorCount: Int,
    val nonsenseRatio: Float,
    val averageWordLength: Float,
    val coherenceScore: Float
) {
    companion object {
        val EMPTY = TextAnalysisSnapshot(
            wordCount = 0,
            uniqueWordRatio = 0f,
            positiveWordCount = 0,
            connectorCount = 0,
            nonsenseRatio = 0f,
            averageWordLength = 0f,
            coherenceScore = 0f
        )
    }
}

enum class AnalysisMode {
    MODEL,
    DEMO
}

data class DetectorState(
    val ready: Boolean,
    val message: String,
    val mode: AnalysisMode
)

data class DetectionResult(
    val score: Float,
    val label: String,
    val subtitle: String,
    val isLie: Boolean,
    val mode: AnalysisMode,
    val sourceText: String = "",
    val textStats: TextAnalysisSnapshot = TextAnalysisSnapshot.EMPTY
)
