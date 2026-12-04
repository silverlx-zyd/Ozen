package com.ozen.app.asr

import kotlinx.coroutines.flow.Flow

sealed interface RecognitionEvent {
    data class Partial(val text: String) : RecognitionEvent
    /** [confidence] is the mean token log-probability when the engine reports one (closer to 0 is surer). */
    data class Final(val text: String, val endedAtMs: Long, val confidence: Float? = null) : RecognitionEvent
    /** A phrase the engine heard but must not translate, e.g. speech in another language. For the log only. */
    data class Ignored(val text: String, val reason: String, val confidence: Float? = null) : RecognitionEvent
    data class Error(val code: Int, val recoverable: Boolean, val message: String = "") : RecognitionEvent
}

enum class RecognizerEngine { SYSTEM, EMBEDDED }

/** One Hebrew recognizer behind one event stream (AD-3). The flow completes when recognition ends. */
interface HebrewRecognizer {
    fun start(): Flow<RecognitionEvent>
    fun stop()
}
