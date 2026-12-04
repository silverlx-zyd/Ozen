package com.ozen.app.translate

import com.google.gson.JsonParser
import com.ozen.app.translate.nllb.NllbTokenizer
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test

class NllbTokenizerTest {
    /** A tiny vocabulary: ids 0..3 are the control tokens, then letters and one merge ("▁a" + "b" -> "▁ab"). */
    private val tiny = """
        {"added_tokens":[{"id":0,"content":"<s>"},{"id":1,"content":"<pad>"},{"id":2,"content":"</s>"},{"id":3,"content":"<unk>"},
                         {"id":10,"content":"heb_Hebr"},{"id":11,"content":"rus_Cyrl"}],
         "normalizer":null,
         "model":{"type":"BPE","vocab":{"<s>":0,"<pad>":1,"</s>":2,"<unk>":3,"▁":4,"a":5,"b":6,"▁a":7,"▁ab":8,"c":9},
                  "merges":["▁ a","▁a b"]}}
    """.trimIndent()

    private fun load(json: String) = NllbTokenizer.load(json.byteInputStream())

    @Test fun `merges apply in rank order and the language tag and end token frame the text`() {
        val ids = load(tiny).encode("ab c", "heb_Hebr")
        // "▁ab" then "▁" "c" (no merge for "▁c")
        assertEquals(listOf(10, 8, 4, 9, 2), ids.toList())
    }

    @Test fun `characters missing from the vocabulary fuse into one unknown token`() {
        val ids = load(tiny).encode("zzz", "heb_Hebr")
        assertEquals(listOf(10, 4, 3, 2), ids.toList())
    }

    @Test fun `decode joins tokens, restores spaces and skips control tokens`() {
        val tok = load(tiny)
        assertEquals("ab c", tok.decode(listOf(0, 8, 4, 9, 2, 11)))
    }

    @Test fun `extra whitespace is collapsed`() {
        val tok = load(tiny)
        assertEquals(tok.encode("ab c", "heb_Hebr").toList(), tok.encode("  ab \n  c ", "heb_Hebr").toList())
    }

    /** Needs the real tokenizer.json: `-Dozen.nllb.dir=<folder with the NLLB files>`; fixtures come from the Hugging Face reference. */
    @Test fun `ids match the Hugging Face tokenizer on Hebrew sentences`() {
        val dir = System.getProperty("ozen.nllb.dir")
        assumeTrue("set -Dozen.nllb.dir to run", dir != null && File(dir, "tokenizer.json").isFile)
        val tok = File(dir!!, "tokenizer.json").inputStream().use { NllbTokenizer.load(it) }
        val fixtures = javaClass.getResourceAsStream("/nllb-fixtures.json")!!.reader().use { JsonParser.parseReader(it).asJsonArray }
        var checked = 0
        for (f in fixtures) {
            val text = f.asJsonObject["text"].asString
            val expected = f.asJsonObject["ids"].asJsonArray.map { it.asInt }.toMutableList()
            // The reference keeps a lone "▁" for trailing spaces; the app trims them.
            if (text != text.trim()) expected.removeAt(expected.size - 2)
            assertEquals("tokens of: $text", expected, tok.encode(text, "heb_Hebr").toList())
            checked++
        }
        assertEquals(fixtures.size(), checked)
    }
}
