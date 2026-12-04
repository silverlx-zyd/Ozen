package com.ozen.app.asr

import android.content.Context
import com.ozen.app.setup.PackSource

// Placeholder until epic-embedded-recognizer lands its engine behind HebrewRecognizer (AD-3).
fun embeddedSources(context: Context): List<PackSource> = emptyList()

fun embeddedRecognizer(context: Context): HebrewRecognizer = object : HebrewRecognizer {
    override fun start() = kotlinx.coroutines.flow.flow<RecognitionEvent> {
        emit(RecognitionEvent.Error(-1, false, "встроенный движок ещё не установлен"))
    }
    override fun stop() = Unit
}
