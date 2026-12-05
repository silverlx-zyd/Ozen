package com.ozen.app.setup

import org.junit.Assert.assertEquals
import org.junit.Test

class SilenceSettingTest {
    @Test fun `silence time stays within the supported range`() {
        assertEquals(MIN_SILENCE, clampSilence(0.0f), 0f)
        assertEquals(MAX_SILENCE, clampSilence(5.0f), 0f)
        assertEquals(0.8f, clampSilence(0.8f), 0f)
        assertEquals(DEFAULT_SILENCE, clampSilence(DEFAULT_SILENCE), 0f)
    }
}
