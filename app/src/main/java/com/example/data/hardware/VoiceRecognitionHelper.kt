package com.example.data.hardware

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.data.model.VoiceRecognitionUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceRecognitionHelper(
    context: Context,
    private val permissionsManager: DevicePermissionsManager
) {
    private val appContext = context.applicationContext
    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        VoiceRecognitionUiState(
            isRecognizerAvailable = SpeechRecognizer.isRecognitionAvailable(appContext)
        )
    )
    val state: StateFlow<VoiceRecognitionUiState> = _state.asStateFlow()

    fun startListening(onRecognizedQuery: (String) -> Unit = {}) {
        if (!permissionsManager.hasMicrophonePermission()) {
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = "Microphone permission required for voice search"
            )
            return
        }
        val available = SpeechRecognizer.isRecognitionAvailable(appContext)
        if (!available) {
            _state.value = _state.value.copy(
                isListening = false,
                isRecognizerAvailable = false,
                errorMessage = "On-device speech recognition service is unavailable on this device"
            )
            return
        }

        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(
                    isListening = true,
                    partialText = "",
                    errorMessage = null
                )
            }

            override fun onBeginningOfSpeech() = Unit

            override fun onRmsChanged(rmsdB: Float) {
                _state.value = _state.value.copy(rmsDb = rmsdB)
            }

            override fun onBufferReceived(buffer: ByteArray?) = Unit

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                _state.value = _state.value.copy(
                    isListening = false,
                    rmsDb = 0f,
                    errorMessage = mapSpeechError(error)
                )
            }

            override fun onResults(results: Bundle?) {
                val spoken = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                _state.value = _state.value.copy(
                    isListening = false,
                    rmsDb = 0f,
                    recognizedQuery = spoken,
                    partialText = spoken.orEmpty(),
                    errorMessage = if (spoken.isNullOrBlank()) "No callsign recognized" else null
                )
                if (!spoken.isNullOrBlank()) {
                    onRecognizedQuery(spoken)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.trim()
                if (!partial.isNullOrBlank()) {
                    _state.value = _state.value.copy(partialText = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            _state.value = _state.value.copy(
                isListening = true,
                errorMessage = null,
                partialText = ""
            )
            recognizer.startListening(intent)
        }.onFailure { err ->
            _state.value = _state.value.copy(
                isListening = false,
                errorMessage = err.localizedMessage ?: "Unable to start microphone recognition"
            )
        }
    }

    fun stopListening() {
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        _state.value = _state.value.copy(isListening = false, rmsDb = 0f)
    }

    fun clearRecognizedQuery() {
        _state.value = _state.value.copy(recognizedQuery = null)
    }

    private fun mapSpeechError(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio recording error"
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission not granted"
        SpeechRecognizer.ERROR_NO_MATCH -> "No matching speech detected"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected before timeout"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition network error"
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is currently busy"
        else -> "Speech recognition error ($code)"
    }
}
