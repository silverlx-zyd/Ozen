package com.ozen.app.translate

import com.ozen.app.translate.nllb.NllbTranslator
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SwitchingTranslatorTest {
    private fun fake(tag: String) = object : Translator {
        override val name = tag
        override suspend fun translate(hebrew: String) = "$tag:$hebrew"
    }

    @Test fun `each phrase goes to the engine chosen at that moment`() = runTest {
        var chosen = TranslatorEngine.MLKIT
        val t = SwitchingTranslator({ chosen }, fake("mlkit"), fake("nllb"))
        assertEquals("mlkit:a", t.translate("a")); assertEquals("mlkit", t.name)
        chosen = TranslatorEngine.NLLB
        assertEquals("nllb:b", t.translate("b")); assertEquals("nllb", t.name)
    }

    @Test fun `a 4-gram that was already generated is banned from repeating`() {
        val history = listOf(5, 6, 7, 8, 1, 5, 6, 7)
        assertEquals(setOf(8), NllbTranslator.bannedByRepetition(history))
        assertEquals(emptySet<Int>(), NllbTranslator.bannedByRepetition(listOf(5, 6)))
        assertEquals(emptySet<Int>(), NllbTranslator.bannedByRepetition(listOf(1, 2, 3, 4, 5, 6, 7)))
    }
}
