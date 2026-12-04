package com.ozen.app.translate.nllb

import com.google.gson.stream.JsonReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.Normalizer

/**
 * The NLLB-200 tokenizer (byte-pair encoding over a SentencePiece vocabulary), read from the Hugging Face
 * `tokenizer.json`. Only what translation needs: Hebrew text in, token ids out, and Russian ids back to text.
 *
 * Differences from the reference: normalization is NFKC plus whitespace cleanup instead of SentencePiece's
 * precompiled character map; the two agree on ordinary Hebrew text.
 */
class NllbTokenizer private constructor(
    private val vocab: Map<String, Int>,
    private val tokens: Array<String?>,
    /** (idA shl 18 | idB) shl 20 | rank, sorted. */
    private val merges: LongArray,
    val specials: Map<String, Int>,
) {
    val eosId get() = EOS

    fun languageId(code: String): Int = specials[code] ?: error("Нет языкового кода $code")

    /** Ids for [text] as the encoder expects them: source language tag, the text, then end of sentence. */
    fun encode(text: String, sourceLang: String): IntArray {
        val ids = ArrayList<Int>()
        ids += languageId(sourceLang)
        for (word in pretokenize(normalize(text))) ids += bpe(word)
        ids += EOS
        return ids.toIntArray()
    }

    /** Text for generated ids; control and language tokens are skipped. */
    fun decode(ids: List<Int>): String {
        val sb = StringBuilder()
        for (id in ids) {
            if (id <= UNK || id >= tokens.size) continue
            sb.append(tokens[id] ?: continue)
        }
        return sb.toString().replace(SPACE_MARK, ' ').trim()
    }

    internal fun normalize(text: String): String {
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val sb = StringBuilder(nfkc.length)
        for (ch in nfkc) {
            when {
                ch == '\u200B' || ch == '\u200C' || ch == '\u200D' || ch == '\uFEFF' -> Unit // zero width
                ch == '\n' || ch == '\r' || ch == '\t' || ch == ' ' -> sb.append(' ')
                Character.isISOControl(ch) -> Unit
                else -> sb.append(ch)
            }
        }
        return sb.toString().replace(Regex(" {2,}"), " ").trim()
    }

    /** Metaspace: every word becomes "▁word". */
    internal fun pretokenize(text: String): List<String> =
        text.split(' ').filter { it.isNotEmpty() }.map { SPACE_MARK + it }

    private fun bpe(word: String): List<Int> {
        // Start from single characters; characters missing from the vocabulary become one fused <unk>.
        val syms = ArrayList<Int>()
        var i = 0
        while (i < word.length) {
            val cp = word.codePointAt(i)
            val s = String(Character.toChars(cp))
            i += s.length
            val id = vocab[s] ?: UNK
            if (id == UNK && syms.isNotEmpty() && syms.last() == UNK) continue
            syms += id
        }
        while (syms.size > 1) {
            var bestRank = Int.MAX_VALUE
            var bestAt = -1
            for (k in 0 until syms.size - 1) {
                val a = syms[k]; val b = syms[k + 1]
                if (a == UNK || b == UNK) continue
                val r = rankOf(a, b)
                if (r < bestRank) { bestRank = r; bestAt = k }
            }
            if (bestAt < 0) break
            val merged = vocab[tokens[syms[bestAt]]!! + tokens[syms[bestAt + 1]]!!] ?: break
            syms[bestAt] = merged
            syms.removeAt(bestAt + 1)
        }
        return syms
    }

    private fun rankOf(a: Int, b: Int): Int {
        val key = ((a.toLong() shl 18) or b.toLong()) shl 20
        var lo = 0
        var hi = merges.size - 1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val v = merges[mid]
            if ((v shr 20) < (key shr 20)) lo = mid + 1
            else if ((v shr 20) > (key shr 20)) hi = mid - 1
            else return (v and RANK_MASK).toInt()
        }
        return Int.MAX_VALUE
    }

    companion object {
        const val PAD = 1
        const val EOS = 2
        const val UNK = 3
        private const val SPACE_MARK = '▁'
        private const val RANK_MASK = (1L shl 20) - 1

        /** Streams the 17 MB file once, so the whole JSON tree is never held in memory. */
        fun load(input: InputStream): NllbTokenizer {
            val vocab = HashMap<String, Int>(300_000)
            val specials = HashMap<String, Int>()
            var mergeKeys = LongArray(0)
            JsonReader(InputStreamReader(input, Charsets.UTF_8).buffered(1 shl 16)).use { r ->
                r.beginObject()
                while (r.hasNext()) {
                    when (r.nextName()) {
                        "added_tokens" -> {
                            r.beginArray()
                            while (r.hasNext()) {
                                var id = -1; var content = ""
                                r.beginObject()
                                while (r.hasNext()) when (r.nextName()) {
                                    "id" -> id = r.nextInt()
                                    "content" -> content = r.nextString()
                                    else -> r.skipValue()
                                }
                                r.endObject()
                                specials[content] = id
                            }
                            r.endArray()
                        }
                        "model" -> {
                            r.beginObject()
                            while (r.hasNext()) when (r.nextName()) {
                                "vocab" -> {
                                    r.beginObject()
                                    while (r.hasNext()) { val t = r.nextName(); vocab[t] = r.nextInt() }
                                    r.endObject()
                                }
                                "merges" -> mergeKeys = readMerges(r, vocab)
                                else -> r.skipValue()
                            }
                            r.endObject()
                        }
                        else -> r.skipValue()
                    }
                }
                r.endObject()
            }
            val size = maxOf(vocab.values.max(), specials.values.max()) + 1
            val tokens = arrayOfNulls<String>(size)
            for ((t, id) in vocab) tokens[id] = t
            for ((t, id) in specials) tokens[id] = null // control and language tags never print
            mergeKeys.sort()
            return NllbTokenizer(vocab, tokens, mergeKeys, specials)
        }

        private fun readMerges(r: JsonReader, vocab: Map<String, Int>): LongArray {
            var out = LongArray(1 shl 19)
            var n = 0
            r.beginArray()
            var rank = 0
            while (r.hasNext()) {
                val pair = r.nextString()
                val sp = pair.indexOf(' ')
                val a = vocab[pair.substring(0, sp)]
                val b = vocab[pair.substring(sp + 1)]
                if (a != null && b != null) {
                    if (n == out.size) out = out.copyOf(n * 2)
                    out[n++] = (((a.toLong() shl 18) or b.toLong()) shl 20) or rank.toLong()
                }
                rank++
            }
            r.endArray()
            return out.copyOf(n)
        }
    }
}
