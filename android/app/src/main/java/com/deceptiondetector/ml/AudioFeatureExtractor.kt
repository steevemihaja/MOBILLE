package com.deceptiondetector.ml

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class AudioFeatureExtractor {

    fun chunkRms(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f

        var sumSquares = 0.0
        for (sample in samples) {
            val normalized = sample / Short.MAX_VALUE.toFloat()
            sumSquares += normalized * normalized
        }

        return sqrt((sumSquares / samples.size).toFloat()).coerceIn(0f, 1f)
    }

    fun extract(data: ShortArray): AudioFeatureSet {
        if (data.isEmpty()) {
            return AudioFeatureSet(FloatArray(FEATURE_COUNT), AudioMetrics.EMPTY)
        }

        val samples = FloatArray(data.size) { data[it] / 32768f }

        var sum = 0f
        var sumSquares = 0f
        var sumAbs = 0f
        var peak = 0f
        var crossings = 0
        var activeCount = 0
        var clippingCount = 0
        var absoluteDeltaSum = 0f
        var previous = samples.first()
        val absoluteSamples = FloatArray(samples.size)

        for (index in samples.indices) {
            val sample = samples[index].coerceIn(-1f, 1f)
            val absSample = abs(sample)
            absoluteSamples[index] = absSample

            sum += sample
            sumSquares += sample * sample
            sumAbs += absSample
            peak = max(peak, absSample)

            if (absSample > 0.03f) {
                activeCount++
            }
            if (absSample >= 0.98f) {
                clippingCount++
            }

            if (index > 0) {
                val crossesZero = (sample >= 0f && previous < 0f) || (sample < 0f && previous >= 0f)
                if (crossesZero) {
                    crossings++
                }
                absoluteDeltaSum += abs(sample - previous)
            }

            previous = sample
        }

        val size = samples.size.toFloat()
        val mean = sum / size
        var varianceAccumulator = 0f
        var thirdMoment = 0f
        var fourthMoment = 0f

        for (sample in samples) {
            val centered = sample - mean
            val squared = centered * centered
            varianceAccumulator += squared
            thirdMoment += squared * centered
            fourthMoment += squared * squared
        }

        val variance = varianceAccumulator / size
        val stdDev = sqrt(max(variance, EPSILON))
        val skewness = (thirdMoment / size) / ((stdDev * stdDev * stdDev) + EPSILON)
        val kurtosis = (fourthMoment / size) / ((variance * variance) + EPSILON)
        val rms = sqrt(max(sumSquares / size, 0f))
        val meanAbs = sumAbs / size
        val zeroCrossingRate = crossings.toFloat() / max(samples.size - 1, 1).toFloat()
        val clippingRatio = clippingCount.toFloat() / size
        val activityRatio = activeCount.toFloat() / size
        val meanAbsDelta = absoluteDeltaSum / max(samples.size - 1, 1).toFloat()
        val dynamicRange = percentile(absoluteSamples, 0.95f) - percentile(absoluteSamples, 0.05f)
        val crestFactor = peak / (rms + EPSILON)

        val metrics = AudioMetrics(
            rms = rms.coerceIn(0f, 1f),
            peak = peak.coerceIn(0f, 1f),
            meanAbsolute = meanAbs.coerceIn(0f, 1f),
            zeroCrossingRate = zeroCrossingRate.coerceIn(0f, 1f),
            variance = variance.coerceIn(0f, 1f),
            dynamicRange = dynamicRange.coerceIn(0f, 1f),
            crestFactor = crestFactor.coerceAtLeast(0f),
            clippingRatio = clippingRatio.coerceIn(0f, 1f),
            activityRatio = activityRatio.coerceIn(0f, 1f),
            meanAbsDelta = meanAbsDelta.coerceIn(0f, 1f),
            skewness = skewness,
            kurtosis = kurtosis
        )

        val featureVector = FloatArray(FEATURE_COUNT)
        featureVector[0] = normalize(meanAbs * 4f)
        featureVector[1] = normalize(rms * 4f)
        featureVector[2] = normalize(peak)
        featureVector[3] = normalize(variance * 8f)
        featureVector[4] = normalize(zeroCrossingRate * 6f)
        featureVector[5] = normalize(dynamicRange)
        featureVector[6] = normalize(crestFactor / 8f)
        featureVector[7] = normalize(clippingRatio * 20f)
        featureVector[8] = normalize(activityRatio)
        featureVector[9] = normalize(meanAbsDelta * 8f)
        featureVector[10] = sigmoid(skewness / 2f)
        featureVector[11] = sigmoid((kurtosis - 3f) / 2f)
        
        // Complément pour atteindre 15 features (alignement avec train_model.py)
        featureVector[12] = normalize(mean / 2f + 0.5f)
        featureVector[13] = sigmoid(variance)
        featureVector[14] = normalize(peak - rms)

        return AudioFeatureSet(featureVector, metrics)
    }

    private fun normalize(value: Float): Float = value.coerceIn(0f, 1f)

    private fun sigmoid(value: Float): Float {
        val clamped = value.coerceIn(-8f, 8f)
        return (1f / (1f + exp(-clamped.toDouble()))).toFloat()
    }

    private fun percentile(values: FloatArray, percentile: Float): Float {
        if (values.isEmpty()) return 0f

        val sorted = values.copyOf()
        sorted.sort()

        val position = (sorted.lastIndex * percentile).coerceIn(0f, sorted.lastIndex.toFloat())
        val lower = position.toInt()
        val upper = min(lower + 1, sorted.lastIndex)
        val fraction = position - lower

        return sorted[lower] * (1f - fraction) + sorted[upper] * fraction
    }

    private companion object {
        const val FEATURE_COUNT = 15
        const val EPSILON = 1e-6f
    }
}
