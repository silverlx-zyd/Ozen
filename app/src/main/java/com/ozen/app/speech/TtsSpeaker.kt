package com.ozen.app.speech

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val RUSSIAN: Locale = Locale.forLanguageTag("ru-RU")

/**
 * Android TextToSpeech with an offline Russian voice on the media stream (AD-7).
 * Never starts Bluetooth SCO and never sets a communication device.
 */
class TtsSpeaker(private val context: Context) : Speaker {
    private var tts: TextToSpeech? = null
    private val ids = AtomicInteger()

    private suspend fun engine(): TextToSpeech {
        tts?.let { return it }
        val engine = suspendCancellableCoroutine { cont ->
            var created: TextToSpeech? = null
            created = TextToSpeech(context) { status ->
                val t = created
                if (status == TextToSpeech.SUCCESS && t != null) cont.resume(t)
                else cont.resumeWithException(IllegalStateException("TTS init failed: $status"))
            }
        }
        engine.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        engine.language = RUSSIAN
        offlineRussianVoice(engine)?.let { engine.voice = it }
        tts = engine
        return engine
    }

    override suspend fun speak(text: String, rate: Float, onStart: () -> Unit) {
        val engine = engine()
        engine.setSpeechRate(rate)
        val done = CompletableDeferred<Unit>()
        val id = "ozen-${ids.incrementAndGet()}"
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) { if (utteranceId == id) onStart() }
            override fun onDone(utteranceId: String?) { if (utteranceId == id) done.complete(Unit) }
            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                if (utteranceId == id) done.completeExceptionally(IllegalStateException("TTS error"))
            }
            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (utteranceId == id) done.complete(Unit)
            }
        })
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) {
            throw IllegalStateException("TTS rejected the text")
        }
        try {
            withTimeout(SPEAK_TIMEOUT_MS) { done.await() }
        } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
            engine.stop()
            throw IllegalStateException("TTS timed out")
        } catch (e: kotlinx.coroutines.CancellationException) {
            engine.stop()
            throw e
        }
    }

    override fun stop() {
        tts?.stop()
    }

    fun shutdown() {
        tts?.shutdown()
        tts = null
    }

    companion object {
        private const val SPEAK_TIMEOUT_MS = 60_000L

        fun offlineRussianVoice(engine: TextToSpeech) = engine.voices.orEmpty()
            .filter { it.locale.language == "ru" && !it.isNetworkConnectionRequired }
            .minByOrNull { it.quality * -1 }
    }
}
