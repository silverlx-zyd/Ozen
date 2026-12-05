package com.ozen.app.asr.embedded

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LanguageVetoTest {
    @Test fun `whatever the weak language check says about real Hebrew, only Russian-like speech is vetoed`() {
        // Real Hebrew phrases were labelled de, el, tl, nl, it, en by Whisper-tiny: they must still be translated.
        for (code in listOf("he", "de", "el", "tl", "nl", "it", "en", "es", "ar", "ur", null)) {
            assertNull("$code", EmbeddedRecognizer.ignoreReason(code, overlapsPlayback = false))
        }
    }

    @Test fun `russian-like speech is ignored and labelled as echo while our own voice plays`() {
        assertEquals("language:ru", EmbeddedRecognizer.ignoreReason("ru", overlapsPlayback = false))
        assertEquals("language:uk", EmbeddedRecognizer.ignoreReason("uk", overlapsPlayback = false))
        assertEquals("echo:ru", EmbeddedRecognizer.ignoreReason("ru", overlapsPlayback = true))
        assertNull(EmbeddedRecognizer.ignoreReason("de", overlapsPlayback = true)) // not vetoed: could be real Hebrew
    }
}
