package com.ozen.app.asr.embedded

import org.junit.Assert.assertEquals
import org.junit.Test

class PhraseAudioTest {
    @Test fun keepsAddedSamplesInOrderAndClears() {
        val a = PhraseAudio(100)
        a.add(floatArrayOf(1f, 2f)); a.add(floatArrayOf(3f))
        assertEquals(listOf(1f, 2f, 3f), a.take().toList())
        a.clear()
        assertEquals(0, a.take().size)
    }

    @Test fun neverGrowsPastTheCap() {
        val a = PhraseAudio(5)
        repeat(10) { a.add(floatArrayOf(1f, 1f, 1f)) }
        assertEquals(5, a.take().size)
    }
}
