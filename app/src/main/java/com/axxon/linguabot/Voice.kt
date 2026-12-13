package com.axxon.linguabot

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
import java.util.Locale

/** Turns your voice into text, using the phone's built-in (free) speech recognition. */
class Ears(
    context: Context,
    private val textCallback: (String) -> Unit,
    private val errorCallback: (Int) -> Unit,
    private val levelCallback: (Float) -> Unit,
) {
    val available: Boolean = SpeechRecognizer.isRecognitionAvailable(context)
    private val recognizer: SpeechRecognizer? =
        if (available) SpeechRecognizer.createSpeechRecognizer(context) else null

    init {
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) = levelCallback(((rmsdB + 2f) / 12f).coerceIn(0f, 1f))
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() = levelCallback(0f)
            override fun onError(error: Int) { levelCallback(0f); errorCallback(error) }
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
            override fun onResults(results: Bundle?) {
                val text = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (text.isBlank()) errorCallback(SpeechRecognizer.ERROR_NO_MATCH) else textCallback(text)
            }
        })
    }

    fun start(languageTag: String) {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer?.startListening(intent)
    }

    fun stop() = recognizer?.cancel()

    fun destroy() = recognizer?.destroy()
}

/** Speaks text out loud, using the phone's built-in (free) voices. */
class Mouth(context: Context) {
    data class Line(val text: String, val locale: Locale, val rate: Float = 1f)

    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private var lastId: String? = null
    private var whenDone: (() -> Unit)? = null
    private var counter = 0

    private val tts: TextToSpeech = TextToSpeech(context.applicationContext) { status ->
        ready = status == TextToSpeech.SUCCESS
    }

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) = finished(utteranceId)
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) = finished(utteranceId)
            override fun onError(utteranceId: String?, errorCode: Int) = finished(utteranceId)
        })
    }

    private fun finished(id: String?) {
        if (id != null && id == lastId) {
            main.post {
                val cb = whenDone
                whenDone = null
                cb?.invoke()
            }
        }
    }

    /** True if the phone has a voice installed for this language. */
    fun canSpeak(locale: Locale): Boolean =
        ready && tts.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE

    fun speak(lines: List<Line>, onDone: () -> Unit) {
        val todo = lines.filter { it.text.isNotBlank() }
        if (!ready || todo.isEmpty()) { onDone(); return }
        whenDone = onDone
        todo.forEachIndexed { i, line ->
            tts.setLanguage(line.locale)
            tts.setSpeechRate(line.rate)
            val id = "u${counter++}"
            if (i == todo.lastIndex) lastId = id
            tts.speak(line.text, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, id)
        }
    }

    fun stop() {
        whenDone = null
        lastId = null
        tts.stop()
    }

    fun destroy() = tts.shutdown()
}
