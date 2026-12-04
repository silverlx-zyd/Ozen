package com.ozen.app.setup

import android.content.Context
import android.content.Intent
import android.os.Build
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.asr.SystemRecognizer
import com.ozen.app.speech.RUSSIAN
import com.ozen.app.speech.TtsSpeaker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** The system recognizer's he-IL pack; its state is also the "Hebrew offline" answer (OQ-1). */
class SystemRecognizerSource(private val context: Context) : PackSource {
    override val id = "system-he"
    override val label = "Распознавание иврита (встроенное)"
    override val engines = setOf(RecognizerEngine.SYSTEM)

    override suspend fun check(): CheckResult = withContext(Dispatchers.Main) {
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            return@withContext CheckResult(PackState.FAILED, "Иврит офлайн: НЕТ — на этом телефоне нет встроенного распознавания речи")
        }
        if (Build.VERSION.SDK_INT < 33) {
            return@withContext CheckResult(PackState.MISSING, "Иврит офлайн: пока нет — проверка требует Android 13 или новее")
        }
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        try {
            val support = withTimeoutOrNull(15_000) {
                suspendCancellableCoroutine<RecognitionSupport?> { cont ->
                    recognizer.checkRecognitionSupport(recognizerIntent(), context.mainExecutor,
                        object : RecognitionSupportCallback {
                            override fun onSupportResult(recognitionSupport: RecognitionSupport) { if (cont.isActive) cont.resume(recognitionSupport) }
                            override fun onError(error: Int) { if (cont.isActive) cont.resume(null) }
                        })
                }
            } ?: return@withContext CheckResult(PackState.FAILED, "Не удалось проверить поддержку иврита")
            classify(support.installedOnDeviceLanguages, support.supportedOnDeviceLanguages)
        } finally {
            recognizer.destroy()
        }
    }

    override suspend fun download(): CheckResult {
        if (Build.VERSION.SDK_INT < 33) return check()
        // Keep the recognizer alive while the pack downloads; destroying it may cancel the download.
        val recognizer = withContext(Dispatchers.Main) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context).also { it.triggerModelDownload(recognizerIntent()) }
        }
        try {
            var last = check()
            repeat(60) { // wait up to 2 minutes for the language pack
                if (last.state == PackState.READY) return last
                delay(2000)
                last = check()
            }
            return if (last.state == PackState.READY) last
            else CheckResult(PackState.FAILED, "Иврит офлайн: пока нет — языковой пакет не загрузился. Нажмите «Повторить»")
        } finally {
            withContext(Dispatchers.Main) { recognizer.destroy() }
        }
    }

    private fun recognizerIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, SystemRecognizer.LANGUAGE_TAG)
    }

    companion object {
        private fun isHebrew(tag: String) =
            tag.replace('_', '-').lowercase().let { it == "he-il" || it == "he" || it == "iw-il" || it == "iw" }

        fun classify(installed: List<String>, supported: List<String>): CheckResult = when {
            installed.any(::isHebrew) -> CheckResult(PackState.READY, "Иврит офлайн: ДА")
            supported.any(::isHebrew) -> CheckResult(PackState.MISSING, "Иврит офлайн: пока нет, языковой пакет можно скачать")
            else -> CheckResult(PackState.FAILED, "Иврит офлайн: НЕТ — встроенное распознавание его не поддерживает")
        }
    }
}

class MlKitSource : PackSource {
    override val id = "mlkit-he-ru"
    override val label = "Перевод иврит → русский"
    override val translators = setOf(com.ozen.app.translate.TranslatorEngine.MLKIT)

    private val models = listOf(TranslateLanguage.HEBREW, TranslateLanguage.RUSSIAN)
        .map { TranslateRemoteModel.Builder(it).build() }

    override suspend fun check(): CheckResult {
        val manager = RemoteModelManager.getInstance()
        val ready = models.all { manager.isModelDownloaded(it).await() }
        return if (ready) CheckResult(PackState.READY) else CheckResult(PackState.MISSING)
    }

    override suspend fun download(): CheckResult {
        val translator = Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(TranslateLanguage.HEBREW)
                .setTargetLanguage(TranslateLanguage.RUSSIAN).build()
        )
        try {
            translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        } finally {
            translator.close()
        }
        return check()
    }
}

class RussianVoiceSource(private val context: Context) : PackSource {
    override val id = "tts-ru"
    override val label = "Русский голос (офлайн)"

    override suspend fun check(): CheckResult = withContext(Dispatchers.Main) {
        val tts = suspendCancellableCoroutine<TextToSpeech?> { cont ->
            var created: TextToSpeech? = null
            created = TextToSpeech(context) { status -> cont.resume(if (status == TextToSpeech.SUCCESS) created else null) }
        } ?: return@withContext CheckResult(PackState.FAILED, "Синтезатор речи не запустился")
        try {
            val voice = TtsSpeaker.offlineRussianVoice(tts)
            val availability = tts.isLanguageAvailable(RUSSIAN)
            if (voice != null && availability >= TextToSpeech.LANG_AVAILABLE) CheckResult(PackState.READY)
            else CheckResult(PackState.MISSING, "Установите русский голос: Настройки → Синтез речи → загрузить данные")
        } finally {
            tts.shutdown()
        }
    }

    /** A TTS voice cannot be downloaded silently; the settings screen opens the system installer. */
    override suspend fun download(): CheckResult = check()
}
