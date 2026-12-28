package com.itachi.android.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Android voice controller: multi-language SpeechRecognizer (EN / Bengali / Hindi)
 * + TextToSpeech with live audio amplitude for the cockpit HUD waveform.
 */
class VoiceController(
    private val context: Context,
    private val onTranscript: (String) -> Unit,
    private val onStateChange: (listening: Boolean, speaking: Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private val _listening = MutableStateFlow(false)
    val listening: StateFlow<Boolean> = _listening.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    tts?.setSpeechRate(1.02f)
                    tts?.setPitch(0.95f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _speaking.value = true
                            onStateChange(_listening.value, true)
                        }

                        override fun onDone(utteranceId: String?) {
                            _speaking.value = false
                            _rmsLevel.value = 0f
                            onStateChange(_listening.value, false)
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _speaking.value = false
                            _rmsLevel.value = 0f
                            onStateChange(_listening.value, false)
                        }
                    })
                }
            }
        }
    }

    fun startListening(languageTag: String = "en-IN") {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                onError("Speech recognition service is unavailable on this device.")
                return@post
            }
            hush()
            stopListening()
            _partialText.value = ""
            recognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _listening.value = true
                        onStateChange(true, _speaking.value)
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _rmsLevel.value = norm
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _rmsLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _listening.value = false
                        _rmsLevel.value = 0f
                        onStateChange(false, _speaking.value)
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is needed."
                            else -> ""
                        }
                        if (msg.isNotEmpty()) onError(msg)
                    }

                    override fun onResults(results: Bundle?) {
                        _listening.value = false
                        _rmsLevel.value = 0f
                        onStateChange(false, _speaking.value)
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim().orEmpty()
                        _partialText.value = ""
                        if (spoken.isNotEmpty()) onTranscript(spoken)
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val p = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()?.trim().orEmpty()
                        _partialText.value = p
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            runCatching { recognizer?.startListening(intent) }.onFailure {
                _listening.value = false
                onError("Could not start microphone.")
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.destroy() }
            recognizer = null
            _listening.value = false
            _rmsLevel.value = 0f
            onStateChange(false, _speaking.value)
        }
    }

    fun speak(text: String, lang: String = "en") {
        if (!ttsReady || text.isBlank()) return
        mainHandler.post {
            val locale = when (lang) {
                "bn" -> Locale("bn", "IN")
                "hi" -> Locale("hi", "IN")
                "hinglish" -> Locale("en", "IN")
                else -> Locale("en", "US")
            }
            val avail = tts?.isLanguageAvailable(locale) ?: TextToSpeech.LANG_NOT_SUPPORTED
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                tts?.language = locale
            } else {
                tts?.language = Locale.US
            }
            val clean = text.replace(Regex("[*`#]+"), "").take(800)
            tts?.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "itachi_${System.currentTimeMillis()}")
        }
    }

    fun hush() {
        mainHandler.post {
            runCatching { tts?.stop() }
            _speaking.value = false
            _rmsLevel.value = 0f
            onStateChange(_listening.value, false)
        }
    }

    fun release() {
        stopListening()
        hush()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
