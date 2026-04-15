package com.deceptiondetector

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.material3.MaterialTheme
import com.deceptiondetector.audio.AudioRecorder
import com.deceptiondetector.data.DetectionHistoryRepository
import com.deceptiondetector.ml.DeceptionDetector
import com.deceptiondetector.ml.SpeechVerdictEngine
import com.deceptiondetector.speech.SpeechRecognitionController
import com.deceptiondetector.utils.NotificationHelper
import com.deceptiondetector.utils.AppSettingsStore
import com.deceptiondetector.ui.MainScreen
import com.deceptiondetector.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    // Initialisation simple pour le test (sans DI type Hilt/Koin)
    private val viewModel by lazy {
        MainViewModel(
            audioRecorder = AudioRecorder(),
            detector = DeceptionDetector(this),
            settingsStore = AppSettingsStore(this),
            historyRepository = DetectionHistoryRepository(this),
            speechRecognitionController = SpeechRecognitionController(this),
            speechVerdictEngine = SpeechVerdictEngine(),
            notificationHelper = NotificationHelper(this)
        )
    }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted: Boolean ->
        viewModel.setMicrophonePermission(isGranted)
        if (!isGranted) {
            Toast.makeText(
                this,
                "L'accès au micro est nécessaire pour analyser la voix.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        checkPermissions()

        setContent {
            MaterialTheme {
                MainScreen(
                    viewModel = viewModel,
                    onShareReport = { report -> shareReport(report) },
                    onCopyReport = { report -> copyToClipboard(report) },
                    onExportReport = { report -> exportReport(report) }
                )
            }
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText("Deception Report", text)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "Copié dans le presse-papier", Toast.LENGTH_SHORT).show()
    }

    private fun shareReport(text: String) {
        val sendIntent = Intent().apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, text)
            type = "text/plain"
        }
        val shareIntent = Intent.createChooser(sendIntent, "Partager le rapport")
        startActivity(shareIntent)
    }

    private fun exportReport(text: String) {
        val fileName = "Rapport_Detection_${System.currentTimeMillis()}.txt"
        try {
            openFileOutput(fileName, Context.MODE_PRIVATE).use {
                it.write(text.toByteArray())
            }
            Toast.makeText(this, "Rapport exporté sous : $fileName", Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            Toast.makeText(this, "Erreur lors de l'export : ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) 
            == PackageManager.PERMISSION_GRANTED) {
            viewModel.setMicrophonePermission(true)
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
