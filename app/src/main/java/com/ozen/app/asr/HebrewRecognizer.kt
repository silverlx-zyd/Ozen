package com.ozen.app.asr

import kotlinx.coroutines.flow.Flow

sealed interface RecognitionEvent {
    data class Partial(val text: String) : RecognitionEvent
    data class Final(val text: String, val endedAtMs: Long) : RecognitionEvent
    data class Error(val code: Int, val recoverable: Boolean, val message: String = "") : RecognitionEvent
}

enum class RecognizerEngine { SYSTEM, EMBEDDED }

/** One Hebrew recognizer behind one event stream (AD-3). The flow completes when recognition ends. */
interface HebrewRecognizer {
    fun start(): Flow<RecognitionEvent>
    fun stop()
}
