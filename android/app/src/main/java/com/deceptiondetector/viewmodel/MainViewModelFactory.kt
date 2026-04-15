package com.deceptiondetector.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.deceptiondetector.audio.AudioRecorder
import com.deceptiondetector.data.DetectionHistoryRepository
import com.deceptiondetector.ml.DeceptionDetector
import com.deceptiondetector.ml.SpeechVerdictEngine
import com.deceptiondetector.speech.SpeechRecognitionController
import com.deceptiondetector.utils.AppSettingsStore
import com.deceptiondetector.utils.NotificationHelper

class MainViewModelFactory(
    private val audioRecorder: AudioRecorder,
    private val detector: DeceptionDetector,
    private val settingsStore: AppSettingsStore,
    private val historyRepository: DetectionHistoryRepository,
    private val speechRecognitionController: SpeechRecognitionController,
    private val speechVerdictEngine: SpeechVerdictEngine,
    private val notificationHelper: NotificationHelper
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(
                audioRecorder,
                detector,
                settingsStore,
                historyRepository,
                speechRecognitionController,
                speechVerdictEngine,
                notificationHelper
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
