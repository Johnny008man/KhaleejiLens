package com.khaleejilens.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale

/**
 * Small TTS facade for Arabic output. Initialised lazily on the application context; if the
 * device has no Arabic voice it says so once instead of silently reading it with an English voice.
 */
object Speech {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var arabicAvailable = true
    private var warned = false
    private var queued: String? = null

    fun speak(context: Context, text: String) {
        if (text.isBlank()) return
        val app = context.applicationContext
        val current = engine
        if (current == null) {
            queued = text
            engine = TextToSpeech(app) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    ready = false
                    return@TextToSpeech
                }
                val tts = engine ?: return@TextToSpeech
                val ar = Locale("ar")
                val result = tts.setLanguage(ar)
                arabicAvailable = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
                tts.setSpeechRate(0.92f)
                tts.setPitch(1.0f)
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = Unit
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = Unit
                })
                ready = true
                queued?.let { pending ->
                    queued = null
                    utter(tts, pending)
                }
            }
            return
        }
        if (!ready) {
            queued = text
            return
        }
        if (!arabicAvailable) {
            if (!warned) {
                warned = true
                Toast.makeText(app, "No Arabic voice installed. Add one in Android settings > Text-to-speech.", Toast.LENGTH_LONG).show()
            }
            return
        }
        utter(current, text)
    }

    private fun utter(tts: TextToSpeech, text: String) {
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "khaleeji-${text.hashCode()}")
    }

    fun stop() {
        engine?.stop()
    }

    fun shutdown() {
        engine?.shutdown()
        engine = null
        ready = false
    }
}
