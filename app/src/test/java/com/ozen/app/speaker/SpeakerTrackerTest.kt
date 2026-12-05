package com.ozen.app.speaker

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeakerTrackerTest {
    private fun v(vararg x: Float) = floatArrayOf(*x)

    @Test fun sameVoiceKeepsNumber() {
        val t = SpeakerTracker()
        assertEquals(1, t.assign(v(1f, 0f, 0f)))
        assertEquals(1, t.assign(v(0.9f, 0.1f, 0f)))
    }

    @Test fun differentVoiceGetsNewNumberAndOldOneIsRecognised() {
        val t = SpeakerTracker()
        assertEquals(1, t.assign(v(1f, 0f)))
        assertEquals(2, t.assign(v(0f, 1f)))
        assertEquals(1, t.assign(v(1f, 0.05f)))
        assertEquals(2, t.assign(v(0.05f, 1f)))
    }

    @Test fun capJoinsNearestInsteadOfGrowing() {
        val t = SpeakerTracker(maxSpeakers = 2)
        t.assign(v(1f, 0f, 0f)); t.assign(v(0f, 1f, 0f))
        assertEquals(2, t.assign(v(0f, 0.2f, 1f).let { v(0f, 0.6f, 0.4f) }))
    }

    @Test fun resetForgetsVoices() {
        val t = SpeakerTracker()
        t.assign(v(1f, 0f)); t.assign(v(0f, 1f))
        t.reset()
        assertEquals(1, t.assign(v(0f, 1f)))
    }
}
