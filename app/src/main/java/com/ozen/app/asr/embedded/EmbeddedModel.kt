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
    private const val BASE = "https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he/resolve/main/sherpa-onnx/"
    val FILES = mapOf(
        "encoder.int8.onnx" to 70_478_964L,
        "decoder.int8.onnx" to 1_049_105L,
        "joiner.int8.onnx" to 771_805L,
        "tokens.txt" to 17_086L,
    )

    fun dir(context: Context) = File(context.filesDir, "models/zipformer2-66m-streaming-he")

    fun present(context: Context) = FILES.all { (name, size) -> File(dir(context), name).let { it.isFile && it.length() == size } }

    fun config(context: Context): OnlineRecognizerConfig {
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
                rule1 = EndpointRule(false, 1.6f, 0.0f),
                rule2 = EndpointRule(true, 0.8f, 0.0f),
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

    override suspend fun download(): CheckResult = withContext(Dispatchers.IO) {
        val dir = EmbeddedModel.dir(context).also { it.mkdirs() }
        for ((name, size) in EmbeddedModel.FILES) {
            val target = File(dir, name)
            if (target.isFile && target.length() == size) continue
            val tmp = File(dir, "$name.part")
            val conn = URL("https://huggingface.co/ivrit-ai/zipformer2-66m-streaming-he/resolve/main/sherpa-onnx/$name")
                .openConnection() as HttpURLConnection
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
        check()
    }
}
