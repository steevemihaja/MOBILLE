package com.deceptiondetector.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

class SpeechRecognitionController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = if (SpeechRecognizer.isRecognitionAvailable(appContext)) {
        SpeechRecognizer.createSpeechRecognizer(appContext)
    } else {
        null
    }
    private var currentLanguageTag: String = DEFAULT_LANGUAGE_TAG
    private var partialCallback: ((String) -> Unit)? = null
    private var finalCallback: ((String) -> Unit)? = null
    private var errorCallback: ((String) -> Unit)? = null

    init {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) = Unit

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                dispatchError(errorMessageFor(error))
            }

            override fun onResults(results: Bundle) {
                dispatchFinal(extractBestResult(results))
            }

            override fun onPartialResults(partialResults: Bundle) {
                dispatchPartial(extractBestResult(partialResults))
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
    }

    fun isAvailable(): Boolean = recognizer != null

    fun startListening(
        languageTag: String = DEFAULT_LANGUAGE_TAG,
        onPartialResult: (String) -> Unit,
        onFinalResult: (String) -> Unit,
        onError: (String) -> Unit
    ): Boolean {
        val speechRecognizer = recognizer ?: return false
        currentLanguageTag = languageTag.ifBlank { DEFAULT_LANGUAGE_TAG }
        partialCallback = onPartialResult
        finalCallback = onFinalResult
        errorCallback = onError

        return try {
            speechRecognizer.startListening(buildIntent(currentLanguageTag))
            true
        } catch (exception: Exception) {
            dispatchError(exception.localizedMessage ?: "Impossible de demarrer la reconnaissance vocale.")
            false
        }
    }

    fun stopListening() {
        recognizer?.stopListening()
    }

    fun cancel() {
        recognizer?.cancel()
    }

    fun close() {
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        partialCallback = null
        finalCallback = null
        errorCallback = null
    }

    private fun buildIntent(languageTag: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
        }
    }

    private fun extractBestResult(bundle: Bundle?): String {
        val results = bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        return results?.firstOrNull().orEmpty().trim()
    }

    private fun errorMessageFor(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Erreur audio pendant la reconnaissance."
            SpeechRecognizer.ERROR_CLIENT -> "Erreur client de reconnaissance vocale."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Permission micro manquante."
            SpeechRecognizer.ERROR_NETWORK -> "Erreur reseau de reconnaissance vocale."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Delai reseau depasse."
            SpeechRecognizer.ERROR_NO_MATCH -> "Aucun mot reconnu."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Le moteur vocal est deja occupe."
            SpeechRecognizer.ERROR_SERVER -> "Erreur serveur de reconnaissance vocale."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Aucune parole detectee."
            else -> "Erreur de reconnaissance vocale."
        }
    }

    private fun dispatchPartial(text: String) {
        if (text.isBlank()) return
        mainHandler.post {
            partialCallback?.invoke(text)
        }
    }

    private fun dispatchFinal(text: String) {
        mainHandler.post {
            finalCallback?.invoke(text)
        }
    }

    private fun dispatchError(message: String) {
        mainHandler.post {
            errorCallback?.invoke(message)
        }
    }

    private companion object {
        const val DEFAULT_LANGUAGE_TAG = "fr-FR"
    }
}
