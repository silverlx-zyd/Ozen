package com.ozen.app.translate

import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await

/** Google ML Kit on-device translation, Hebrew to Russian. Models come from Prepare only (AD-11). */
class MlKitTranslator : Translator {
    private val client = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.HEBREW)
            .setTargetLanguage(TranslateLanguage.RUSSIAN)
            .build()
    )

    override val name = "mlkit"

    override suspend fun translate(hebrew: String): String = client.translate(hebrew).await()
}
