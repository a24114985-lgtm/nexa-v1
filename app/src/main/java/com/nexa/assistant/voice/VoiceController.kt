package com.nexa.assistant.voice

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

/** Speech-to-text (listening) and text-to-speech (speaking). Must be used from the main thread. */
class VoiceController(context: Context) {
    enum class State { IDLE, LISTENING, SPEAKING }

    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(State.IDLE)
    val state: StateFlow<State> = _state.asStateFlow()

    private val _partial = MutableStateFlow("")
    val partial: StateFlow<String> = _partial.asStateFlow()

    private val _level = MutableStateFlow(0f)
    val level: StateFlow<Float> = _level.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    var onResult: ((String) -> Unit)? = null
    var onNoSpeech: (() -> Unit)? = null
    var onFatal: (() -> Unit)? = null
    var onSpeechDone: (() -> Unit)? = null

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: Pair<String, String>? = null

    fun clearError() {
        _error.value = null
    }

    // ------------------------------------------------------------------ listening

    fun startListening(lang: String) {
        stopSpeaking()
        _error.value = null
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            _error.value = "Speech recognition is not available on this phone. Install or enable the Google app."
            onFatal?.invoke()
            return
        }
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(ctx)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                _level.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _level.value = 0f
            }

            override fun onError(error: Int) {
                _level.value = 0f
                _partial.value = ""
                _state.value = State.IDLE
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> onNoSpeech?.invoke()
                    SpeechRecognizer.ERROR_CLIENT -> {}
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail("Microphone permission is needed.")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        fail("Speech recognition needs an internet connection.")
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> fail("The speech service is busy. Try again.")
                    else -> fail("Could not listen (error $error).")
                }
            }

            override fun onResults(results: Bundle?) {
                _level.value = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                _partial.value = ""
                _state.value = State.IDLE
                onResult?.invoke(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val t = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (!t.isNullOrBlank()) _partial.value = t
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, ctx.packageName)
        }
        _partial.value = ""
        _state.value = State.LISTENING
        r.startListening(intent)
    }

    private fun fail(msg: String) {
        _error.value = msg
        onFatal?.invoke()
    }

    fun stopListening() {
        recognizer?.cancel()
        _level.value = 0f
        _partial.value = ""
        if (_state.value == State.LISTENING) _state.value = State.IDLE
    }

    // ------------------------------------------------------------------ speaking

    private fun clean(text: String): String =
        text.replace(Regex("""[*_`#>]+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(3500)

    fun speak(text: String, lang: String) {
        val t = clean(text)
        if (t.isEmpty()) {
            main.post { onSpeechDone?.invoke() }
            return
        }
        if (tts == null) {
            pendingSpeech = t to lang
            tts = TextToSpeech(ctx) { status ->
                main.post {
                    ttsReady = status == TextToSpeech.SUCCESS
                    val p = pendingSpeech
                    pendingSpeech = null
                    if (ttsReady && p != null) doSpeak(p.first, p.second)
                    else if (!ttsReady) {
                        _error.value = "Text-to-speech is not available on this phone."
                        onSpeechDone?.invoke()
                    }
                }
            }
        } else if (ttsReady) {
            doSpeak(t, lang)
        } else {
            pendingSpeech = t to lang
        }
    }

    private fun doSpeak(text: String, lang: String) {
        val engine = tts ?: return
        val result = engine.setLanguage(Locale.forLanguageTag(lang))
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            _error.value = "This phone has no voice for that language. Install it in Android Settings -> Text-to-speech."
            engine.setLanguage(Locale.getDefault())
        }
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) {
                main.post {
                    _state.value = State.IDLE
                    onSpeechDone?.invoke()
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                main.post {
                    _state.value = State.IDLE
                    onSpeechDone?.invoke()
                }
            }
        })
        _state.value = State.SPEAKING
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "nexa-reply")
    }

    fun stopSpeaking() {
        pendingSpeech = null
        tts?.stop()
        if (_state.value == State.SPEAKING) _state.value = State.IDLE
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
    }

    fun shutdown() {
        recognizer?.destroy()
        recognizer = null
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
