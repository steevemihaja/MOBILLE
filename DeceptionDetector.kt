package com.deceptiondetector.ml

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.io.FileInputStream
import java.nio.channels.FileChannel

enum class AnalysisMode { MODEL, DEMO }

class DeceptionDetector(private val context: Context) {
    private var interpreter: Interpreter? = null
    var isReady = false

    init {
        try {
            val model = loadModelFile()
            interpreter = Interpreter(model)
            isReady = true
        } catch (e: Exception) {
            isReady = false
        }
    }

    private fun loadModelFile(): ByteBuffer {
        val fileDescriptor = context.assets.openFd("deception_model.tflite")
        val inputStream = FileInputStream(fileDescriptor.fileDescriptor)
        val fileChannel = inputStream.channel
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, fileDescriptor.startOffset, fileDescriptor.declaredLength)
    }

    fun analyze(features: FloatArray): Float {
        if (!isReady) return (0..100).random() / 100f // Mode Demo
        
        val output = Array(1) { FloatArray(1) }
        interpreter?.run(arrayOf(features), output)
        return output[0][0]
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}