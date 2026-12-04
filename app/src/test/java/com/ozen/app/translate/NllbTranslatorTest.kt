package com.ozen.app.translate

import com.ozen.app.translate.nllb.NllbTranslator
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Runs the real model through ONNX Runtime on the JVM. Opt-in: `-Dozen.nllb.dir=<folder with the three NLLB files>`
 * (encoder_model_quantized.onnx, decoder_model_merged_quantized.onnx, tokenizer.json).
 */
class NllbTranslatorTest {
    private val dir = System.getProperty("ozen.nllb.dir")?.let(::File)

    private fun translator(): NllbTranslator {
        assumeTrue("set -Dozen.nllb.dir to run", dir != null && File(dir, "tokenizer.json").isFile)
        return NllbTranslator(dir!!)
    }

    @Test fun `translates Hebrew straight to Russian`() = runBlocking {
        val t = translator()
        val load = System.nanoTime()
        t.warmUp()
        println("NLLB load ${(System.nanoTime() - load) / 1_000_000} ms")
        // Wording can differ slightly between runtimes and optimization levels, so check the key phrases.
        val cases = mapOf(
            "הרופא אמר שצריך לקחת את התרופה פעמיים ביום אחרי האוכל" to listOf("Врач сказал", "два раза в день после еды"),
            "אני רוצה לקבוע תור לשבוע הבא" to listOf("Я хочу", "на следующую неделю"),
            "מזג האוויר היום יפה מאוד והשמש זורחת" to listOf("Сегодня", "погода", "солнце"),
            "שלום, מה שלומך היום?" to listOf("как"),
        )
        for ((hebrew, parts) in cases) {
            val start = System.nanoTime()
            val got = t.translate(hebrew)
            println("NLLB ${(System.nanoTime() - start) / 1_000_000} ms: $hebrew => $got")
            for (p in parts) assertTrue("'$p' in '$got'", got.contains(p))
            assertTrue("Russian letters only, no tags: $got", !got.contains("_") && got.any { it in 'А'..'я' })
        }
        t.release()
    }

    @Test fun `empty or punctuation-only text translates to nothing without failing`() = runBlocking {
        val t = translator()
        assertEquals("", t.translate("   "))
        assertTrue(t.translate("...").length < 20)
        t.release()
    }
}
