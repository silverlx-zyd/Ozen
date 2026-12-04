package com.ozen.app.translate

/** Which engine turns Hebrew text into Russian. Both run on the device; only Prepare downloads. */
enum class TranslatorEngine { MLKIT, NLLB }

interface Translator {
    /** Short engine name written to the session log, so two engines can be compared on real speech. */
    val name: String get() = "unknown"

    /** Hebrew to Russian, on the device. Throws on failure. */
    suspend fun translate(hebrew: String): String
}
