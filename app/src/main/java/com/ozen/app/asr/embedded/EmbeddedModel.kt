package com.ozen.app.asr.embedded

import android.content.Context
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.setup.CheckResult
import com.ozen.app.setup.PackSource
import com.ozen.app.setup.PackState
import com.ozen.app.setup.DEFAULT_SILENCE
import com.ozen.app.setup.clampSilence
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * The embedded Hebrew model on sherpa-onnx (AD-10): ivrit.ai streaming Zipformer, int8.
 * Files live in app-private storage and are fetched by Prepare; the APK never bundles them (E04-REQ-06).
 */
object EmbeddedModel {
    const val ID = "embedded-he"
    const val BASE_URL = "https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he/resolve/main/sherpa-onnx/"
    val FILES = mapOf(
        "encoder.int8.onnx" to 70_478_964L,
        "decoder.int8.onnx" to 1_049_105L,
        "joiner.int8.onnx" to 771_805L,
        "tokens.txt" to 17_086L,
    )

    fun dir(context: Context) = File(context.filesDir, "models/zipformer2-66m-streaming-he")

    fun present(context: Context) = FILES.all { (name, size) -> File(dir(context), name).let { it.isFile && it.length() == size } }

    fun config(context: Context, silenceSec: Float = DEFAULT_SILENCE): OnlineRecognizerConfig {
        val d = dir(context)
        return OnlineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OnlineModelConfig(
                transducer = OnlineTransducerModelConfig(
                    encoder = File(d, "encoder.int8.onnx").path,
                    decoder = File(d, "decoder.int8.onnx").path,
                    joiner = File(d, "joiner.int8.onnx").path,
                ),
                tokens = File(d, "tokens.txt").path,
                numThreads = 2,
                provider = "cpu",
                modelType = "zipformer2",
            ),
            endpointConfig = EndpointConfig(
                rule1 = EndpointRule(false, maxOf(1.6f, silenceSec), 0.0f),
                rule2 = EndpointRule(true, clampSilence(silenceSec), 0.0f), // silence after speech closes a phrase
                rule3 = EndpointRule(false, 0.0f, 15.0f),
            ),
            enableEndpoint = true,
            decodingMethod = "greedy_search",
        )
    }
}

class EmbeddedModelSource(private val context: Context) : PackSource {
    override val id = EmbeddedModel.ID
    override val label = "Распознавание иврита (свой движок, ≈72 МБ)"
    override val engines = setOf(RecognizerEngine.EMBEDDED)

    override suspend fun check(): CheckResult = withContext(Dispatchers.Default) {
        if (!EmbeddedModel.present(context)) return@withContext CheckResult(PackState.MISSING)
        try {
            OnlineRecognizer(config = EmbeddedModel.config(context)).release() // E04-REQ-08: must load
            CheckResult(PackState.READY)
        } catch (e: Throwable) {
            EmbeddedModel.dir(context).deleteRecursively() // corrupt: remove so Retry downloads it again
            CheckResult(PackState.FAILED, "Модель не загрузилась: ${e.message}")
        }
    }

    override suspend fun download(): CheckResult {
        downloadFiles(EmbeddedModel.dir(context), EmbeddedModel.FILES) { EmbeddedModel.BASE_URL + it }
        return check()
    }
}

/**
 * Whisper-tiny used only to name the spoken language of a phrase, so speech that is not Hebrew is never
 * pushed through the Hebrew-only recognizer and translated (the recognizer cannot say "this is not Hebrew").
 */
object LanguageIdModel {
    const val ID = "embedded-lid"
    private const val BASE = "https://huggingface.co/csukuangfj/sherpa-onnx-whisper-tiny/resolve/main/"
    val FILES = mapOf(
        "tiny-encoder.int8.onnx" to 12_937_772L,
        "tiny-decoder.int8.onnx" to 89_855_401L,
        "tiny-tokens.txt" to 816_730L,
    )

    fun dir(context: Context) = File(context.filesDir, "models/whisper-tiny-lid")
    fun url(name: String) = BASE + name
    fun present(context: Context) = FILES.all { (name, size) -> File(dir(context), name).let { it.isFile && it.length() == size } }

    fun config(context: Context): com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationConfig {
        val d = dir(context)
        return com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationConfig(
            whisper = com.k2fsa.sherpa.onnx.SpokenLanguageIdentificationWhisperConfig(
                encoder = File(d, "tiny-encoder.int8.onnx").path,
                decoder = File(d, "tiny-decoder.int8.onnx").path,
            ),
            numThreads = 2,
        )
    }
}

internal suspend fun downloadFiles(dir: File, files: Map<String, Long>, urlOf: (String) -> String) = withContext(Dispatchers.IO) {
    dir.mkdirs()
    for ((name, size) in files) {
        val target = File(dir, name)
        if (target.isFile && target.length() == size) continue
        val tmp = File(dir, "$name.part")
        val conn = URL(urlOf(name)).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000; conn.readTimeout = 30_000
            conn.inputStream.use { input -> tmp.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    ensureActive()
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                }
            } }
        } finally {
            conn.disconnect()
        }
        if (tmp.length() != size) { tmp.delete(); error("Файл $name скачан не полностью") }
        tmp.renameTo(target)
    }
}

class LanguageIdSource(private val context: Context) : PackSource {
    override val id = LanguageIdModel.ID
    override val label = "Определение языка речи (≈103 МБ)"
    override val engines = setOf(RecognizerEngine.EMBEDDED)

    override suspend fun check(): CheckResult = withContext(Dispatchers.Default) {
        if (!LanguageIdModel.present(context)) return@withContext CheckResult(PackState.MISSING)
        try {
            com.k2fsa.sherpa.onnx.SpokenLanguageIdentification(config = LanguageIdModel.config(context)).release()
            CheckResult(PackState.READY)
        } catch (e: Throwable) {
            LanguageIdModel.dir(context).deleteRecursively()
            CheckResult(PackState.FAILED, "Модель не загрузилась: ${e.message}")
        }
    }

    override suspend fun download(): CheckResult {
        downloadFiles(LanguageIdModel.dir(context), LanguageIdModel.FILES, LanguageIdModel::url)
        return check()
    }
}

/** Voice-print model (WeSpeaker ResNet34): tells speakers apart so each phrase can carry a "who" label. */
object SpeakerModel {
    const val ID = "embedded-speaker"
    const val URL = "https://github.com/k2-fsa/sherpa-onnx/releases/download/speaker-recongition-models/wespeaker_en_voxceleb_resnet34.onnx"
    const val FILE = "wespeaker_en_voxceleb_resnet34.onnx"
    const val SIZE = 26_534_365L

    fun dir(context: Context) = File(context.filesDir, "models/wespeaker")
    fun present(context: Context) = File(dir(context), FILE).let { it.isFile && it.length() == SIZE }

    fun config(context: Context) = com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractorConfig(
        model = File(dir(context), FILE).path, numThreads = 1,
    )
}

class SpeakerSource(private val context: Context) : PackSource {
    override val id = SpeakerModel.ID
    override val label = "Определение говорящего (≈27 МБ)"
    override val engines = setOf(RecognizerEngine.EMBEDDED)

    override suspend fun check(): CheckResult = withContext(Dispatchers.Default) {
        if (!SpeakerModel.present(context)) return@withContext CheckResult(PackState.MISSING)
        try {
            com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor(config = SpeakerModel.config(context)).release()
            CheckResult(PackState.READY)
        } catch (e: Throwable) {
            SpeakerModel.dir(context).deleteRecursively()
            CheckResult(PackState.FAILED, "Модель не загрузилась: ${e.message}")
        }
    }

    override suspend fun download(): CheckResult {
        downloadFiles(SpeakerModel.dir(context), mapOf(SpeakerModel.FILE to SpeakerModel.SIZE)) { SpeakerModel.URL }
        return check()
    }
}
