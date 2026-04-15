package com.deceptiondetector.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch
import kotlinx.coroutines.isActive
import kotlin.math.sqrt

class AudioRecorder {
    private var audioRecord: AudioRecord? = null
    private val isRecording = AtomicBoolean(false)
    private var recordingJob: Job? = null
    private val recordingScope = CoroutineScope(Dispatchers.IO)
    
    private val _amplitudeFlow = MutableStateFlow(0f)
    val amplitudeFlow = _amplitudeFlow.asStateFlow()

    companion object {
        private const val SAMPLE_RATE = 16000
        private const val CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
        private const val AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT
        private val BUFFER_SIZE = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT)
    }

    @SuppressLint("MissingPermission")
    fun startRecording(onDataReceived: (ShortArray) -> Unit, onError: (String) -> Unit): Boolean {
        if (isRecording.get()) return true

        try {
            audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                BUFFER_SIZE
            )

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                onError("Impossible d'initialiser le micro")
                return false
            }

            audioRecord?.startRecording()
            isRecording.set(true)

            recordingJob = recordingScope.launch {
                val buffer = ShortArray(BUFFER_SIZE)
                while (isRecording.get() && isActive) {
                    val readSize = audioRecord?.read(buffer, 0, buffer.size) ?: 0
                    if (readSize > 0) {
                        val chunk = buffer.copyOf(readSize)
                        onDataReceived(chunk)
                        updateAmplitude(chunk)
                    }
                }
            }

            return true
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Erreur inconnue")
            return false
        }
    }

    private fun updateAmplitude(data: ShortArray) {
        var sum = 0.0
        for (sample in data) {
            val normalized = sample / 32768f
            sum += normalized * normalized
        }
        val rms = sqrt(sum / data.size).toFloat()
        _amplitudeFlow.value = rms.coerceIn(0f, 1f)
    }

    fun stopRecording() {
        isRecording.set(false)
        recordingJob?.cancel()
        recordingJob = null
        audioRecord?.stop()
        audioRecord?.release()
        audioRecord = null
    }
}