package com.ozen.app.setup

import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.translate.TranslatorEngine
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeSource(
    override val id: String,
    override val engines: Set<RecognizerEngine> = RecognizerEngine.entries.toSet(),
    override val translators: Set<TranslatorEngine> = TranslatorEngine.entries.toSet(),
    var installed: Boolean = false,
    var failDownload: Boolean = false,
) : PackSource {
    override val label = id
    var downloads = 0
    override suspend fun check() = if (installed) CheckResult(PackState.READY) else CheckResult(PackState.MISSING)
    override suspend fun download(): CheckResult {
        downloads++
        if (failDownload) throw IllegalStateException("no network")
        installed = true
        return check()
    }
}

class ReadinessTest {
    @Test fun onlyTheChosenTranslatorsItemsAreDownloadedAndRequired() = runTest {
        val mlkit = FakeSource("mlkit", translators = setOf(TranslatorEngine.MLKIT))
        val nllb = FakeSource("nllb", translators = setOf(TranslatorEngine.NLLB))
        val r = Readiness(listOf(mlkit, nllb))
        r.prepare(RecognizerEngine.SYSTEM, TranslatorEngine.MLKIT)
        assertEquals(1, mlkit.downloads); assertEquals(0, nllb.downloads)
        assertTrue(r.isReady(RecognizerEngine.SYSTEM, TranslatorEngine.MLKIT))
        assertFalse(r.isReady(RecognizerEngine.SYSTEM, TranslatorEngine.NLLB)) // switching engines needs its own pack
        r.prepare(RecognizerEngine.SYSTEM, TranslatorEngine.NLLB)
        assertEquals(1, nllb.downloads)
        assertTrue(r.isReady(RecognizerEngine.SYSTEM, TranslatorEngine.NLLB))
    }

    @Test fun prepareDownloadsMissingItemsOfActiveEngine() = runTest { // E01-REQ-04
        val system = FakeSource("system", setOf(RecognizerEngine.SYSTEM))
        val embedded = FakeSource("embedded", setOf(RecognizerEngine.EMBEDDED))
        val mt = FakeSource("mt")
        val r = Readiness(listOf(system, embedded, mt))
        r.prepare(RecognizerEngine.SYSTEM)
        assertEquals(1, system.downloads); assertEquals(1, mt.downloads); assertEquals(0, embedded.downloads)
        assertTrue(r.isReady(RecognizerEngine.SYSTEM))
        assertFalse(r.isReady(RecognizerEngine.EMBEDDED))
    }

    @Test fun readyItemsAreNotDownloadedAgain() = runTest {
        val mt = FakeSource("mt", installed = true)
        Readiness(listOf(mt)).prepare(RecognizerEngine.SYSTEM)
        assertEquals(0, mt.downloads)
    }

    @Test fun failedDownloadShowsFailedAndRetrySucceeds() = runTest { // E01-REQ-07
        val mt = FakeSource("mt", failDownload = true)
        val r = Readiness(listOf(mt))
        r.prepare(RecognizerEngine.SYSTEM)
        assertEquals(PackState.FAILED, r.items.value.single().state)
        assertEquals("no network", r.items.value.single().detail)
        mt.failDownload = false
        r.prepare(RecognizerEngine.SYSTEM) // Retry
        assertEquals(PackState.READY, r.items.value.single().state)
    }

    @Test fun startIsGatedUntilEveryActiveItemIsReady() = runTest { // E01-REQ-08
        val a = FakeSource("a"); val b = FakeSource("b", failDownload = true)
        val r = Readiness(listOf(a, b))
        assertFalse(r.isReady(RecognizerEngine.SYSTEM))
        r.prepare(RecognizerEngine.SYSTEM)
        assertFalse(r.isReady(RecognizerEngine.SYSTEM))
    }

    @Test fun hebrewVerdictClassification() { // E01-REQ-06
        assertEquals(PackState.READY, SystemRecognizerSource.classify(listOf("en-US", "he-IL"), listOf("he-IL")).state)
        assertEquals(PackState.MISSING, SystemRecognizerSource.classify(listOf("en-US"), listOf("he-IL")).state)
        assertEquals(PackState.FAILED, SystemRecognizerSource.classify(listOf("en-US"), listOf("en-US")).state)
        assertTrue(SystemRecognizerSource.classify(listOf("iw_IL"), emptyList()).detail.contains("ДА"))
    }

    @Test fun cancelledPrepareDoesNotLeaveItemDownloading() = runTest {
        val slow = object : PackSource {
            override val id = "slow"; override val label = "slow"
            override suspend fun check() = CheckResult(PackState.MISSING)
            override suspend fun download(): CheckResult { kotlinx.coroutines.delay(10_000); return CheckResult(PackState.READY) }
        }
        val r = Readiness(listOf(slow))
        val job = launch { r.prepare(RecognizerEngine.SYSTEM) }
        runCurrent()
        assertEquals(PackState.DOWNLOADING, r.items.value.single().state)
        job.cancel(); runCurrent()
        assertEquals(PackState.MISSING, r.items.value.single().state)
    }

    @Test fun secondPrepareWhileRunningIsIgnored() = runTest {
        val src = FakeSource("mt")
        val slow = object : PackSource by src {
            override suspend fun download(): CheckResult { kotlinx.coroutines.delay(1000); return src.download() }
        }
        val r = Readiness(listOf(slow))
        val a = launch { r.prepare(RecognizerEngine.SYSTEM) }
        val b = launch { r.prepare(RecognizerEngine.SYSTEM) }
        advanceUntilIdle(); a.join(); b.join()
        assertEquals(1, src.downloads)
    }
}
