package com.ozen.app.translate.nllb

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import com.ozen.app.translate.Translator
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.LongBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Hebrew to Russian with Meta's NLLB-200 (distilled 600M, int8) on ONNX Runtime: one model that goes straight
 * from Hebrew to Russian, with no English in between (ML Kit pivots through English).
 *
 * Greedy decoding with the key/value cache of the merged decoder. The models load on first use (about a
 * gigabyte of memory), so call [warmUp] when the engine is chosen.
 */
sealed interface NllbState {
    data object Idle : NllbState
    data object Loading : NllbState
    data class Ready(val loadMs: Long) : NllbState
    data class Failed(val reason: String) : NllbState
}

class NllbTranslator(private val dir: File, private val threads: Int = 4) : Translator {
    override val name = "nllb"

    private val lock = Mutex()
    private var tokenizer: NllbTokenizer? = null
    private var encoder: OrtSession? = null
    private var decoder: OrtSession? = null
    private val env: OrtEnvironment get() = OrtEnvironment.getEnvironment()

    private val _state = MutableStateFlow<NllbState>(NllbState.Idle)
    val state: StateFlow<NllbState> = _state.asStateFlow()

    /** Loads the models ahead of the first phrase. Safe to call repeatedly. */
    suspend fun warmUp() = lock.withLock { withContext(Dispatchers.Default) { loadLocked() }; Unit }

    override suspend fun translate(hebrew: String): String = lock.withLock {
        withContext(Dispatchers.Default) {
            val tok = loadLocked()
            val ids = tok.encode(hebrew, SOURCE_LANG)
            if (ids.size <= 2) return@withContext ""
            val maxNew = minOf(MAX_NEW_TOKENS, ids.size * 3 + 10)
            val ctx = currentCoroutineContext()
            try {
                tok.decode(generate(ids, tok.languageId(TARGET_LANG), maxNew) { ctx.ensureActive() }).removePrefix("- ") // the model sometimes opens with a dash
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Throwable) { // native errors must not escape as Errors and crash the app
                throw IllegalStateException("NLLB failed: ${e.message}", e)
            }
        }
    }

    /** Frees the native models (about 1 GB) when the engine is switched away. */
    suspend fun release() = lock.withLock {
        encoder?.close(); decoder?.close()
        encoder = null; decoder = null; tokenizer = null
        _state.value = NllbState.Idle
    }

    /** Loads (once) and records progress; any failure, including a native linking error, becomes a readable one. */
    private fun loadLocked(): NllbTokenizer {
        tokenizer?.let { if (encoder != null && decoder != null) return it }
        _state.value = NllbState.Loading
        val start = System.nanoTime()
        try {
            return loadFiles().also { _state.value = NllbState.Ready((System.nanoTime() - start) / 1_000_000) }
        } catch (e: Throwable) {
            encoder?.close(); decoder?.close(); encoder = null; decoder = null; tokenizer = null
            val reason = e.message ?: e.javaClass.simpleName
            _state.value = NllbState.Failed(reason)
            throw IllegalStateException("NLLB did not load: $reason", e)
        }
    }

    private fun loadFiles(): NllbTokenizer {
        val tok = tokenizer ?: File(dir, NllbModel.TOKENIZER).inputStream().use { NllbTokenizer.load(it) }
        fun session(file: String) = env.createSession(File(dir, file).path, OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(threads)
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.BASIC_OPT) // lighter load, same result for int8
        })
        tokenizer = tok
        encoder = encoder ?: session(NllbModel.ENCODER)
        decoder = decoder ?: session(NllbModel.DECODER)
        return tok
    }

    /** Greedy decoding. Returns the generated ids without the start tokens and the end token. */
    private fun generate(input: IntArray, targetLang: Int, maxNew: Int, checkActive: () -> Unit): List<Int> {
        val enc = encoder!!
        val dec = decoder!!
        val srcLen = input.size
        val closeAtEnd = ArrayList<AutoCloseable>()
        var first: OrtSession.Result? = null // its encoder cache serves every later step
        var last: OrtSession.Result? = null  // its decoder cache feeds the next step
        try {
            val inputIds = tensor(LongArray(srcLen) { input[it].toLong() }, 1, srcLen.toLong()).also { closeAtEnd += it }
            val mask = tensor(LongArray(srcLen) { 1 }, 1, srcLen.toLong()).also { closeAtEnd += it }
            val hidden = enc.run(mapOf("input_ids" to inputIds, "attention_mask" to mask)).also { closeAtEnd += it }
            val hiddenTensor = hidden[0] as OnnxTensor

            // Empty caches for the first step (use_cache_branch = false).
            val empty = HashMap<String, OnnxTensor>()
            for (l in 0 until LAYERS) for (n in CACHE_NAMES) empty["$l.$n"] = emptyCache().also { closeAtEnd += it }
            var decoderPast: Map<String, OnnxTensor> = empty
            var encoderPast: Map<String, OnnxTensor> = empty

            val out = ArrayList<Int>()
            var current = longArrayOf(EOS.toLong(), targetLang.toLong()) // decoder start, forced target language
            for (step in 0 until maxNew) {
                checkActive()
                val cur = tensor(current, 1, current.size.toLong())
                val flag = OnnxTensor.createTensor(env, booleanArrayOf(step > 0))
                val feed = HashMap<String, OnnxTensor>()
                feed["encoder_attention_mask"] = mask
                feed["encoder_hidden_states"] = hiddenTensor
                feed["input_ids"] = cur
                feed["use_cache_branch"] = flag
                for (l in 0 until LAYERS) {
                    feed["past_key_values.$l.decoder.key"] = decoderPast["$l.decoder.key"]!!
                    feed["past_key_values.$l.decoder.value"] = decoderPast["$l.decoder.value"]!!
                    feed["past_key_values.$l.encoder.key"] = encoderPast["$l.encoder.key"]!!
                    feed["past_key_values.$l.encoder.value"] = encoderPast["$l.encoder.value"]!!
                }
                val result = try { dec.run(feed) } finally { cur.close(); flag.close() }
                if (last != null && last !== first) last.close() // the step before no longer feeds anything
                if (first == null) first = result
                last = result

                val next = pickToken((result[0] as OnnxTensor).floatBuffer, current.size - 1, out)
                decoderPast = HashMap<String, OnnxTensor>().also { m ->
                    for (l in 0 until LAYERS) for (n in listOf("decoder.key", "decoder.value")) m["$l.$n"] = result.get("present.$l.$n").get() as OnnxTensor
                }
                if (step == 0) encoderPast = HashMap<String, OnnxTensor>().also { m ->
                    for (l in 0 until LAYERS) for (n in listOf("encoder.key", "encoder.value")) m["$l.$n"] = result.get("present.$l.$n").get() as OnnxTensor
                }
                if (next == EOS) break
                out += next
                current = longArrayOf(next.toLong())
            }
            return out
        } finally {
            runCatching { last?.close() }
            runCatching { first?.close() }
            closeAtEnd.reversed().forEach { runCatching { it.close() } }
        }
    }

    /** Best token for the last position; a token that would complete an already-seen 4-gram is skipped. */
    private fun pickToken(logits: FloatBuffer, position: Int, history: List<Int>): Int {
        val base = position * VOCAB
        val banned = bannedByRepetition(history)
        var best = -1
        var bestScore = Float.NEGATIVE_INFINITY
        for (i in 0 until VOCAB) {
            if (i == PAD || i == UNK || i >= LANG_TAG_START) continue // no padding, unknown or language tags in output
            val v = logits.get(base + i)
            if (v > bestScore && i !in banned) { bestScore = v; best = i }
        }
        return best
    }

    companion object {
        const val SOURCE_LANG = "heb_Hebr"
        const val TARGET_LANG = "rus_Cyrl"
        private const val LAYERS = 12
        private const val HEADS = 16
        private const val HEAD_DIM = 64
        private const val VOCAB = 256_206
        private const val EOS = NllbTokenizer.EOS
        private const val PAD = NllbTokenizer.PAD
        private const val UNK = NllbTokenizer.UNK
        private const val LANG_TAG_START = 256_001
        private const val MAX_NEW_TOKENS = 200
        private const val NO_REPEAT = 4
        private val CACHE_NAMES = listOf("decoder.key", "decoder.value", "encoder.key", "encoder.value")

        /** Tokens that would repeat a 4-gram already generated (stops loops such as "и т.д. и т.д."). */
        internal fun bannedByRepetition(history: List<Int>): Set<Int> {
            if (history.size < NO_REPEAT - 1) return emptySet()
            val tail = history.takeLast(NO_REPEAT - 1)
            val banned = HashSet<Int>()
            for (i in 0..history.size - NO_REPEAT) {
                if ((0 until NO_REPEAT - 1).all { history[i + it] == tail[it] }) banned += history[i + NO_REPEAT - 1]
            }
            return banned
        }

        private fun env(): OrtEnvironment = OrtEnvironment.getEnvironment()

        private fun tensor(data: LongArray, vararg shape: Long): OnnxTensor =
            OnnxTensor.createTensor(env(), LongBuffer.wrap(data), shape)

        private fun emptyCache(): OnnxTensor = OnnxTensor.createTensor(
            env(), ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder()).asFloatBuffer(),
            longArrayOf(1, HEADS.toLong(), 0, HEAD_DIM.toLong()),
        )
    }
}
