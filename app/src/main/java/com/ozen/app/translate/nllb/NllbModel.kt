package com.ozen.app.translate.nllb

import android.content.Context
import com.ozen.app.asr.embedded.downloadFiles
import com.ozen.app.setup.CheckResult
import com.ozen.app.setup.PackSource
import com.ozen.app.setup.PackState
import com.ozen.app.translate.TranslatorEngine
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The NLLB-200 distilled 600M ONNX export (int8) by Xenova, pinned to one revision (CC-BY-NC 4.0, personal use).
 * The decoder is the same file with its output projection computed in int8 (tools/fast_nllb_decoder.py),
 * about ten times faster per word; it is hosted next to the APK.
 */
object NllbModel {
    const val ID = "nllb"
    const val ENCODER = "encoder_model_quantized.onnx"
    const val DECODER = "decoder_model_merged_fast.onnx"
    const val TOKENIZER = "tokenizer.json"
    private const val REVISION = "261c31d1a5732c67cdd16d80e8d6088507c7ccea"
    private const val BASE = "https://huggingface.co/Xenova/nllb-200-distilled-600M/resolve/$REVISION/"

    val FILES = mapOf(
        ENCODER to 419_120_483L,
        DECODER to 475_506_241L,
        TOKENIZER to 17_331_224L,
    )

    private const val DECODER_URL = "https://store.silverlx.com/models/nllb/$DECODER"

    fun url(name: String) = when (name) {
        TOKENIZER -> BASE + name
        DECODER -> DECODER_URL
        else -> BASE + "onnx/$name"
    }
    fun dir(context: Context) = File(context.filesDir, "models/nllb-200-distilled-600m")
    fun present(context: Context) = FILES.all { (name, size) -> File(dir(context), name).let { it.isFile && it.length() == size } }
}

class NllbSource(private val context: Context) : PackSource {
    override val id = NllbModel.ID
    override val label = "Перевод NLLB (≈910 МБ)"
    override val translators = setOf(TranslatorEngine.NLLB)

    /** Sizes are checked here; the models themselves are loaded on first use (loading both takes seconds). */
    override suspend fun check(): CheckResult = withContext(Dispatchers.IO) {
        if (!NllbModel.present(context)) return@withContext CheckResult(PackState.MISSING)
        // Touching the environment loads the native ONNX Runtime, so a linking problem shows up here, not mid-speech.
        try {
            ai.onnxruntime.OrtEnvironment.getEnvironment()
            CheckResult(PackState.READY)
        } catch (e: Throwable) {
            CheckResult(PackState.FAILED, "Движок ONNX не запустился: ${e.message}")
        }
    }

    override suspend fun download(): CheckResult {
        val dir = NllbModel.dir(context)
        downloadFiles(dir, NllbModel.FILES) { NllbModel.url(it) }
        return check()
    }
}
