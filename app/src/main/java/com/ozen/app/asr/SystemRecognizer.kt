package com.ozen.app.asr

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Android on-device SpeechRecognizer, he-IL. Always the on-device variant, never the default
 * cloud-capable one (AD-11). Uses one segmented session where the service supports it (AD-4);
 * the flow completes when the session ends and the controller restarts it.
 */
class SystemRecognizer(
    private val context: Context,
    private val silenceSec: () -> Float = { com.ozen.app.setup.DEFAULT_SILENCE },
) : HebrewRecognizer {
    @Volatile private var current: SpeechRecognizer? = null

    override fun start(): Flow<RecognitionEvent> = callbackFlow {
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        current = recognizer
        var lastSpeechEnd = 0L
        var sawSegments = false
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { lastSpeechEnd = SystemClock.elapsedRealtime() }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                best(partialResults)?.let { trySend(RecognitionEvent.Partial(it)) }
            }

            override fun onSegmentResults(segmentResults: Bundle) {
                sawSegments = true
                best(segmentResults)?.let { trySend(RecognitionEvent.Final(it, endTime(lastSpeechEnd))) }
                lastSpeechEnd = 0L
            }

            override fun onEndOfSegmentedSession() { close() }

            override fun onResults(results: Bundle?) {
                if (sawSegments) { close(); return } // segments were already delivered
                best(results)?.let { trySend(RecognitionEvent.Final(it, endTime(lastSpeechEnd))) }
                close()
            }

            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                    close() // silence is normal; restart
                    return
                }
                trySend(RecognitionEvent.Error(error, isRecoverable(error), describe(error)))
                close()
            }
        })
        recognizer.startListening(intent())
        awaitClose {
            current = null
            recognizer.cancel()
            recognizer.destroy()
        }
    }.flowOn(Dispatchers.Main.immediate)

    override fun stop() {
        current?.stopListening()
    }

    private val segmented = Build.VERSION.SDK_INT >= 33

    private fun intent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_TAG)
        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        val silenceMs = (silenceSec() * 1000).toLong() // a hint; the service may ignore it
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, silenceMs)
        putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, silenceMs)
        putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
        if (segmented) {
            putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, true)
        }
    }

    private fun best(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }

    private fun endTime(speechEnd: Long) = if (speechEnd > 0) speechEnd else SystemClock.elapsedRealtime()

    companion object {
        const val LANGUAGE_TAG = "he-IL"

        fun isRecoverable(error: Int) = when (error) {
            SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> true
            else -> false // network, server, permissions, language: offline Hebrew cannot work
        }

        fun describe(error: Int) = when (error) {
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER ->
                "распознаватель просит сеть (иврит офлайн не поддерживается)"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "нет разрешения на микрофон"
            SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                "язык иврит недоступен офлайн"
            else -> "код ошибки $error"
        }
    }
}
