package com.ozen.app.speaker

import kotlin.math.sqrt

/**
 * Tells voices apart within one session: each new voice print joins the closest known voice, or starts a new one.
 * Numbers are 1-based and mean nothing outside the session. Nothing is stored (INV-3).
 */
class SpeakerTracker(private val threshold: Float = DEFAULT_THRESHOLD, private val maxSpeakers: Int = MAX_SPEAKERS) {
    private class Voice(val sum: FloatArray, var count: Int)

    private val voices = ArrayList<Voice>()

    /** The speaker number for this voice print. */
    @Synchronized
    fun assign(embedding: FloatArray): Int {
        val e = normalize(embedding)
        var best = -1
        var bestSim = -2f
        for ((i, v) in voices.withIndex()) {
            val s = cosine(normalize(v.sum), e)
            if (s > bestSim) { bestSim = s; best = i }
        }
        if (best >= 0 && (bestSim >= threshold || voices.size >= maxSpeakers)) {
            val v = voices[best]
            for (i in e.indices) v.sum[i] += e[i]
            v.count++
            return best + 1
        }
        voices.add(Voice(e.copyOf(), 1))
        return voices.size
    }

    @Synchronized fun reset() = voices.clear()

    companion object {
        const val DEFAULT_THRESHOLD = 0.5f
        const val MAX_SPEAKERS = 6

        private fun normalize(x: FloatArray): FloatArray {
            var n = 0f
            for (v in x) n += v * v
            val d = sqrt(n).takeIf { it > 0f } ?: 1f
            return FloatArray(x.size) { x[it] / d }
        }

        private fun cosine(a: FloatArray, b: FloatArray): Float {
            var s = 0f
            for (i in a.indices) s += a[i] * b[i]
            return s
        }
    }
}
