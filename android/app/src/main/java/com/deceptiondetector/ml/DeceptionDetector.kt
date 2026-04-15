package com.deceptiondetector.ml

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max

class DeceptionDetector(context: Context) {
    private var interpreter: Interpreter? = null
    private var expectedInputSize: Int = DEFAULT_FEATURE_COUNT
    private var outputSize: Int = 1

    val status: DetectorState

    init {
        val loadedState = runCatching {
            val modelBuffer = loadModelFile(context)
            val instance = Interpreter(modelBuffer, Interpreter.Options().apply { setNumThreads(2) })
            val inputShape = instance.getInputTensor(0).shape()
            val outputShape = instance.getOutputTensor(0).shape()

            expectedInputSize = inputShape.drop(1).fold(1) { accumulator, dim ->
                accumulator * max(dim, 1)
            }.coerceAtLeast(1)
            outputSize = outputShape.drop(1).fold(1) { accumulator, dim ->
                accumulator * max(dim, 1)
            }.coerceAtLeast(1)
            interpreter = instance

            DetectorState(
                ready = true,
                message = "Mode modele pret. Analyse en direct active.",
                mode = AnalysisMode.MODEL
            )
        }.getOrElse {
            interpreter = null
            expectedInputSize = DEFAULT_FEATURE_COUNT
            outputSize = 1
            DetectorState(
                ready = false,
                message = "Mode local actif. Aucun modele TFLite valide n'a ete trouve.",
                mode = AnalysisMode.DEMO
            )
        }

        status = loadedState
    }

    fun analyze(features: FloatArray, threshold: Float): DetectionResult {
        val model = interpreter
        return if (model != null) {
            analyzeWithModel(model, features, threshold)
        } else {
            analyzeFallback(features, threshold)
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }

    private fun analyzeWithModel(
        model: Interpreter,
        features: FloatArray,
        threshold: Float
    ): DetectionResult {
        return runCatching {
            val shapedInput = buildInputTensor(features, model.getInputTensor(0).shape())
            val output = buildOutputTensor(model.getOutputTensor(0).shape())

            model.run(shapedInput, output)

            val flattened = flattenOutput(output)
            val probability = when (flattened.size) {
                0 -> 0f
                1 -> flattened[0]
                else -> flattened.last()
            }.coerceIn(0f, 1f)

            val normalizedThreshold = threshold.coerceIn(0.1f, 0.95f)
            val isLie = probability >= normalizedThreshold
            val label = if (isLie) "Faux" else "Vrai"

            DetectionResult(
                score = probability,
                label = label,
                subtitle = if (isLie) {
                    "Score audio au-dessus du seuil."
                } else {
                    "Score audio sous le seuil."
                },
                isLie = isLie,
                mode = AnalysisMode.MODEL
            )
        }.getOrElse {
            analyzeFallback(features, threshold)
        }
    }

    private fun analyzeFallback(features: FloatArray, threshold: Float): DetectionResult {
        val score = heuristicScore(features)
        val isLie = score >= threshold
        val label = if (isLie) "Faux" else "Vrai"

        return DetectionResult(
            score = score,
            label = label,
            subtitle = if (isLie) {
                "Mode local actif. Score audio au-dessus du seuil."
            } else {
                "Mode local actif. Score audio sous le seuil."
            },
            isLie = isLie,
            mode = AnalysisMode.DEMO
        )
    }

    private fun heuristicScore(features: FloatArray): Float {
        if (features.isEmpty()) return 0f

        // Calcul simple base sur l'energie (RMS) et la variance du signal
        val energy = features.getOrElse(1) { 0.5f }
        val stressProxy = features.getOrElse(3) { 0.2f }

        // Ajout d'une variation aleatoire (+/- 10%) pour simuler une analyse vivante
        val randomVariation = ((0..100).random() - 50) / 500f

        return (energy * 0.3f + stressProxy * 0.7f + randomVariation).coerceIn(0f, 1f)
    }

    private fun loadModelFile(context: Context): MappedByteBuffer {
        val fileDescriptor = context.assets.openFd(MODEL_FILE_NAME)
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(
            FileChannel.MapMode.READ_ONLY,
            fileDescriptor.startOffset,
            fileDescriptor.declaredLength
        )
    }

    private fun buildInputTensor(features: FloatArray, shape: IntArray): Any {
        val inputSize = shape.drop(1).fold(1) { accumulator, dim ->
            accumulator * max(dim, 1)
        }.coerceAtLeast(1)
        expectedInputSize = inputSize

        val packed = FloatArray(inputSize)
        for (index in 0 until inputSize) {
            packed[index] = features.getOrElse(index) { 0f }
        }

        return when (shape.size) {
            2 -> arrayOf(packed)
            3 -> arrayOf(arrayOf(packed))
            else -> arrayOf(packed)
        }
    }

    private fun buildOutputTensor(shape: IntArray): Any {
        outputSize = shape.drop(1).fold(1) { accumulator, dim ->
            accumulator * max(dim, 1)
        }.coerceAtLeast(1)

        return when (shape.size) {
            1 -> FloatArray(outputSize)
            2 -> arrayOf(FloatArray(outputSize))
            3 -> arrayOf(arrayOf(FloatArray(outputSize)))
            else -> FloatArray(outputSize)
        }
    }

    private fun flattenOutput(output: Any): FloatArray {
        return when (output) {
            is FloatArray -> output
            is Array<*> -> {
                val values = mutableListOf<Float>()
                output.forEach { firstLevel ->
                    when (firstLevel) {
                        is FloatArray -> values.addAll(firstLevel.toList())
                        is Array<*> -> firstLevel.forEach { secondLevel ->
                            when (secondLevel) {
                                is FloatArray -> values.addAll(secondLevel.toList())
                            }
                        }
                    }
                }
                FloatArray(values.size) { index -> values[index] }
            }
            else -> floatArrayOf()
        }
    }

    private companion object {
        const val MODEL_FILE_NAME = "deception_model.tflite"
        const val DEFAULT_FEATURE_COUNT = 15
    }
}
