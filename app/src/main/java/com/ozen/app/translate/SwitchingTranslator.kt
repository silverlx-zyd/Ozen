package com.ozen.app.translate

/** Sends each phrase to whichever engine is chosen in Settings at that moment. */
class SwitchingTranslator(
    private val chosen: () -> TranslatorEngine,
    private val mlkit: Translator,
    private val nllb: Translator,
) : Translator {
    private fun current() = if (chosen() == TranslatorEngine.NLLB) nllb else mlkit

    override val name: String get() = current().name

    override suspend fun translate(hebrew: String): String = current().translate(hebrew)
}
