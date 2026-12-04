package com.khaleejilens.util

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import java.util.Locale

/**
 * Small TTS facade. It is initialised lazily on the application context and reads Arabic by
 * default; when the device has no voice for the requested language it says so once instead of
 * silently reading Arabic with an English voice.
 */
object Speech {
    private var engine: TextToSpeech? = null
    private var appContext: Context? = null
    private var ready = false
    private var warned = false
    private var appliedTag: String? = null
    private var queued: Request? = null
    private var finished: (() -> Unit)? = null

    private data class Request(val text: String, val tag: String)

    fun speak(
        context: Context,
        text: String,
        languageTag: String = "ar",
        onFinished: (() -> Unit)? = null,
    ) {
        if (text.isBlank()) return
        finished = onFinished
        val app = context.applicationContext
        appContext = app
        val current = engine
        if (current == null) {
            queued = Request(text, languageTag)
            engine = TextToSpeech(app) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    ready = false
                    return@TextToSpeech
                }
                val tts = engine ?: return@TextToSpeech
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) = complete()
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = complete()
                })
                ready = true
                queued?.let { pending ->
                    queued = null
                    utter(tts, pending.text, pending.tag)
                }
            }
            return
        }
        if (!ready) {
            queued = Request(text, languageTag)
            return
        }
        utter(current, text, languageTag)
    }

    private fun complete() {
        val callback = finished
        finished = null
        callback?.invoke()
    }

    private fun utter(tts: TextToSpeech, text: String, tag: String) {
        if (!applyLanguage(tts, tag)) {
            if (!warned) {
                warned = true
                appContext?.let {
                    Toast.makeText(
                        it,
                        "No voice installed for this language. Add one in Android settings > Text-to-speech.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
            complete()
            return
        }
        tts.setSpeechRate(0.92f)
        tts.setPitch(1.0f)
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "khaleeji-${text.hashCode()}")
    }

    /** Applies the country tag when the engine has it, otherwise the plain language. */
    private fun applyLanguage(tts: TextToSpeech, tag: String): Boolean {
        if (appliedTag == tag) return true
        val language = tag.substringBefore('-')
        val candidates = buildList {
            add(Locale.forLanguageTag(tag))
            add(Locale.forLanguageTag(language))
            if (language != "ar") add(Locale.forLanguageTag("ar"))
        }
        val locale = candidates.firstOrNull { tts.isLanguageAvailable(it) >= TextToSpeech.LANG_AVAILABLE }
            ?: candidates.first()
        val result = tts.setLanguage(locale)
        val ok = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        if (ok) appliedTag = tag
        return ok
    }

    fun stop() {
        finished = null
        engine?.stop()
    }

    fun shutdown() {
        engine?.shutdown()
        engine = null
        ready = false
        appliedTag = null
        queued = null
        finished = null
    }
}
