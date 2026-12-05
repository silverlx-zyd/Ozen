package com.ozen.app.session

import com.ozen.app.asr.HebrewRecognizer
import com.ozen.app.asr.RecognitionEvent
import com.ozen.app.audio.OutputDevice
import com.ozen.app.log.SessionLog
import com.ozen.app.speech.Speaker
import com.ozen.app.translate.Translator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private class FakeRecognizer(private val muteCapable: Boolean = false) : HebrewRecognizer {
    override val supportsMute get() = muteCapable
    var mutedNow = false
    override fun setMuted(muted: Boolean) { mutedNow = muted }
    var starts = 0
    var active = 0
    val channels = mutableListOf<Channel<RecognitionEvent>>()
    override fun start(): Flow<RecognitionEvent> = flow {
        starts++; active++
        val ch = Channel<RecognitionEvent>(Channel.UNLIMITED)
        channels += ch
        try { for (e in ch) emit(e) } finally { active-- }
    }
    override fun stop() = Unit
    fun send(e: RecognitionEvent) { channels.last().trySend(e) }
    fun end() { channels.last().close() }
}

private class FakeTranslator(var fail: Boolean = false, var delayMs: Long = 0) : Translator {
    override suspend fun translate(hebrew: String): String {
        if (delayMs > 0) delay(delayMs)
        if (fail) throw IllegalStateException("mt down")
        return "ru:$hebrew"
    }
}

private class FakeSpeaker(private val scope: () -> Long, var speakMs: Long = 1000, var fail: Boolean = false) : Speaker {
    val spoken = mutableListOf<Pair<String, Float>>()
    var stops = 0
    override suspend fun speak(text: String, rate: Float, onStart: () -> Unit) {
        if (fail) throw IllegalStateException("tts down")
        onStart()
        spoken += text to rate
        delay(speakMs)
    }
    override fun stop() { stops++ }
}

private class ListLog : SessionLog {
    val lines = mutableListOf<Map<String, Any?>>()
    override fun append(fields: Map<String, Any?>) { lines += fields }
    fun utterances() = lines.filter { it["type"] == "utterance" }
}

@OptIn(ExperimentalCoroutinesApi::class)
class SessionControllerTest {
    private class Rig(scope: TestScope, device: OutputDevice = OutputDevice.Bluetooth("Phonak"), debounce: Long = 0, muteCapable: Boolean = false, gate: Boolean = true) {
        val recognizer = FakeRecognizer(muteCapable)
        val translator = FakeTranslator()
        val speaker = FakeSpeaker({ scope.currentTime })
        val outputs = MutableStateFlow(device)
        val log = ListLog()
        val controller = SessionController(
            scope = scope.backgroundScope as CoroutineScope,
            recognizer = { recognizer }, translator = translator, speaker = speaker, outputs = outputs,
            log = log, speechRate = { 1.0f }, now = { scope.currentTime }, restartDelayMs = 100, disconnectDebounceMs = debounce, minConfidence = -0.9f,
            gateMic = { gate },
        )
        val state get() = controller.ui.value.state
        val ui get() = controller.ui.value
    }

    private fun TestScope.final(r: Rig, text: String, endedAt: Long = currentTime) {
        r.recognizer.send(RecognitionEvent.Final(text, endedAt)); runCurrent()
    }

    @Test fun startBeginsListening() = runTest { // E01-REQ-09
        val r = Rig(this); r.controller.start(); runCurrent()
        assertEquals(SessionState.LISTENING, r.state)
        assertEquals(1, r.recognizer.active)
    }

    @Test fun phraseIsTranslatedShownSpokenAndLogged() = runTest { // E01-REQ-11..14, 17, 19
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Partial("שלו")); runCurrent()
        assertEquals("שלו", r.ui.partial)
        val speechEnd = currentTime
        advanceTimeBy(300)
        final(r, "שלום", speechEnd)
        assertEquals("ru:שלום", r.speaker.spoken.single().first)
        assertEquals(SessionState.SPEAKING, r.state)
        advanceTimeBy(1100); runCurrent()
        assertEquals(SessionState.LISTENING, r.state)
        val item = r.ui.items.single()
        assertEquals("שלום", item.hebrew); assertEquals("ru:שלום", item.russian); assertEquals(ItemStatus.SPOKEN, item.status)
        val line = r.log.utterances().single()
        assertEquals("שלום", line["hebrew"]); assertEquals("ru:שלום", line["russian"])
        for (k in listOf("speechEnd", "final", "translated", "ttsStart", "ttsEnd", "lagMs")) assertNotNull(k, line[k])
        assertEquals("bluetooth:Phonak", line["device"])
    }

    @Test fun translationThatNeverReturnsIsReportedNotSilent() = runTest { // a hung model must not mean silence
        val r = Rig(this); r.translator.delayMs = Long.MAX_VALUE / 4; r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(ItemStatus.TRANSLATING, r.ui.items.single().status)
        advanceTimeBy(TRANSLATE_TIMEOUT_MS + 1_000); runCurrent()
        assertEquals(Texts.TRANSLATION_FAILED, r.ui.message)
        assertEquals(ItemStatus.FAILED, r.ui.items.single().status)
        assertEquals("translation", r.log.utterances().single()["failure"])
    }

    @Test fun micGateKeepsAMuteCapableRecognizerRunning() = runTest { // INV-4 without tearing the recognizer down
        val r = Rig(this, device = OutputDevice.Speaker, muteCapable = true); r.speaker.speakMs = 2000
        r.controller.start(); runCurrent()
        final(r, "שלום"); advanceTimeBy(500); runCurrent()
        assertEquals(SessionState.PAUSED, r.state) // speaking on the phone speaker: mic gated
        assertTrue(r.recognizer.mutedNow)
        assertEquals(1, r.recognizer.active) // still running, nothing restarted
        advanceTimeBy(3000); runCurrent()
        assertFalse(r.recognizer.mutedNow)
        assertEquals(SessionState.LISTENING, r.state)
        assertEquals(1, r.recognizer.starts)
    }

    @Test fun microphoneStaysOpenWhileSpeakingWhenTheRecognizerCanTellOurVoiceApart() = runTest {
        val r = Rig(this, device = OutputDevice.Speaker, muteCapable = true, gate = false); r.speaker.speakMs = 3000
        r.controller.start(); runCurrent()
        final(r, "שלום"); advanceTimeBy(500); runCurrent()
        assertEquals(SessionState.SPEAKING, r.state) // speaking, but not paused: the mic is not gated
        assertTrue(r.controller.isSpeaking)
        assertFalse(r.recognizer.mutedNow)
        final(r, "מה שלומך") // said while the first translation plays
        assertEquals(2, r.ui.items.size) // heard, not lost
        advanceTimeBy(10_000); runCurrent()
        assertEquals(2, r.speaker.spoken.size)
        assertEquals(1, r.recognizer.starts)
    }

    @Test fun emptyRecognitionIsDropped() = runTest {
        val r = Rig(this); r.controller.start(); runCurrent()
        final(r, "   ")
        assertTrue(r.ui.items.isEmpty())
    }

    @Test fun translationFailureIsShownAndSessionContinues() = runTest { // E01-REQ-16
        val r = Rig(this); r.translator.fail = true; r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(Texts.TRANSLATION_FAILED, r.ui.message)
        assertEquals(ItemStatus.FAILED, r.ui.items.single().status)
        assertEquals(SessionState.LISTENING, r.state)
        assertTrue(r.speaker.spoken.isEmpty())
    }

    @Test fun speechFailureIsShown() = runTest { // E01-REQ-16
        val r = Rig(this); r.speaker.fail = true; r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(Texts.SPEECH_FAILED, r.ui.message)
        assertEquals(SessionState.LISTENING, r.state)
    }

    @Test fun stopEndsSessionAndStopsSpeech() = runTest { // E01-REQ-15
        val r = Rig(this); r.controller.start(); runCurrent()
        final(r, "שלום")
        r.controller.stop(); runCurrent()
        assertEquals(SessionState.STOPPED, r.state)
        assertTrue(r.speaker.stops > 0)
        assertEquals(0, r.recognizer.active)
    }

    @Test fun clearRemovesItemsAndReturnsToIdle() = runTest { // E05-REQ-08
        val r = Rig(this); r.controller.start(); runCurrent(); final(r, "שלום")
        r.controller.stop(); runCurrent()
        r.controller.clear()
        assertTrue(r.ui.items.isEmpty()); assertEquals(SessionState.IDLE, r.state)
    }

    @Test fun recognizerEndingRestartsWithoutUserAction() = runTest { // E02-REQ-01, 05
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.end(); advanceTimeBy(150); runCurrent()
        assertEquals(2, r.recognizer.starts)
        r.recognizer.send(RecognitionEvent.Error(5, true)); advanceTimeBy(150); runCurrent()
        assertEquals(3, r.recognizer.starts)
        assertEquals(SessionState.LISTENING, r.state)
        r.controller.stop(); runCurrent()
        val session = r.log.lines.single { it["type"] == "session" }
        assertEquals(2, session["restarts"]); assertEquals(0, session["touches"]) // E02-REQ-07
    }

    @Test fun fatalRecognizerErrorStopsSessionWithRussianReason() = runTest { // E02-REQ-06
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Error(2, false, "сеть")); runCurrent()
        assertEquals(SessionState.STOPPED, r.state)
        assertTrue(r.ui.message!!.startsWith(Texts.RECOGNITION_FAILED))
    }

    @Test fun touchesAreCountedDuringSession() = runTest { // E02-REQ-07
        val r = Rig(this); r.controller.start(); runCurrent()
        r.controller.touch(); r.controller.touch(); r.controller.stop(); runCurrent()
        assertEquals(2, r.log.lines.single { it["type"] == "session" }["touches"])
    }

    @Test fun backlogSpeedsUpDropsOldestShowsAllAndLogsDrops() = runTest { // E02-REQ-08..11
        val r = Rig(this); r.speaker.speakMs = 3000; r.controller.start(); runCurrent()
        repeat(6) { final(r, "פרק$it") }
        advanceTimeBy(20_000); runCurrent()
        assertEquals(6, r.ui.items.size) // all shown
        val dropped = r.ui.items.count { it.status == ItemStatus.DROPPED }
        assertTrue(dropped >= 1)
        assertEquals(dropped, r.log.utterances().count { it["dropped"] == true })
        assertTrue(r.log.utterances().filter { it["dropped"] == true }.all { it["queueLength"] != null })
        assertTrue(r.speaker.spoken.any { it.second > 1.0f && it.second <= 1.3f + 1e-4f })
        assertTrue(r.speaker.spoken.size + dropped == 6)
    }

    @Test fun phoneSpeakerClosesMicWhileSpeakingAndReopensAfter() = runTest { // E03-REQ-08, 09 (INV-4)
        val r = Rig(this, OutputDevice.Speaker); r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(0, r.recognizer.active)
        assertEquals(SessionState.PAUSED, r.state)
        advanceTimeBy(1100); runCurrent()
        assertEquals(1, r.recognizer.active)
        assertEquals(SessionState.LISTENING, r.state)
    }

    @Test fun lateRecognitionWhileMicClosedIsIgnored() = runTest { // INV-4: no self-translation
        val r = Rig(this, OutputDevice.Speaker); r.controller.start(); runCurrent()
        final(r, "שלום")
        val before = r.recognizer.channels.first()
        before.trySend(RecognitionEvent.Final("echo", currentTime)); runCurrent()
        assertEquals(1, r.ui.items.size)
    }

    @Test fun hearingAidsKeepMicOpenWhileSpeaking() = runTest { // E03-REQ-03
        val r = Rig(this); r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(1, r.recognizer.active)
    }

    @Test fun outputChangeIsShownAndDisconnectPausesWithAlert() = runTest { // E03-REQ-05, 06, 10
        val r = Rig(this); r.controller.start(); runCurrent()
        assertEquals(OutputDevice.Bluetooth("Phonak"), r.ui.output)
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        assertEquals(OutputDevice.Speaker, r.ui.output)
        assertEquals(SessionState.PAUSED, r.state)
        assertTrue(r.ui.disconnectAlert)
        assertEquals(0, r.recognizer.active)
    }

    @Test fun continueOnSpeakerResumes() = runTest { // E03-REQ-11
        val r = Rig(this); r.controller.start(); runCurrent()
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        r.controller.continueOnSpeaker(); runCurrent()
        assertFalse(r.ui.disconnectAlert)
        assertEquals(SessionState.LISTENING, r.state)
        assertEquals(1, r.recognizer.active)
        final(r, "שלום")
        assertEquals(1, r.speaker.spoken.size)
    }

    @Test fun reconnectClosesAlertAndResumesOnHearingAids() = runTest { // E03-REQ-12
        val r = Rig(this); r.controller.start(); runCurrent()
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        r.outputs.value = OutputDevice.Bluetooth("Phonak"); runCurrent()
        assertFalse(r.ui.disconnectAlert)
        assertEquals(SessionState.LISTENING, r.state)
    }

    @Test fun stopFromAlertEndsSession() = runTest { // E03-REQ-10
        val r = Rig(this); r.controller.start(); runCurrent()
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        r.controller.stopFromAlert(); runCurrent()
        assertEquals(SessionState.STOPPED, r.state)
        assertFalse(r.ui.disconnectAlert)
    }

    @Test fun phoneSpeakerFromTheStartNeverShowsDisconnectAlert() = runTest {
        val r = Rig(this, OutputDevice.Speaker); r.controller.start(); runCurrent()
        assertFalse(r.ui.disconnectAlert)
    }

    @Test fun pauseMidSpeechKeepsTheItemAndSpeaksItAgainOnResume() = runTest {
        val r = Rig(this); r.speaker.speakMs = 5000; r.controller.start(); runCurrent()
        final(r, "שלום"); advanceTimeBy(1000)
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        assertEquals(SessionState.PAUSED, r.state)
        r.controller.continueOnSpeaker(); advanceTimeBy(6000); runCurrent()
        assertEquals(2, r.speaker.spoken.size) // once interrupted, once again
        assertEquals(ItemStatus.SPOKEN, r.ui.items.single().status)
        assertEquals(1, r.log.utterances().size)
    }

    @Test fun translationFinishingAfterStopNeverLeaksIntoNextSession() = runTest {
        val r = Rig(this)
        r.translator.delayMs = 500
        r.controller.start(); runCurrent(); final(r, "ישן")
        r.controller.stop(); runCurrent()
        r.controller.start(); runCurrent()
        advanceTimeBy(1000); runCurrent()
        assertTrue(r.speaker.spoken.isEmpty())
        assertEquals(ItemStatus.DROPPED, r.ui.items.single().status)
    }

    @Test fun outputMovingToPhoneSpeakerWhileSpeakingClosesMic() = runTest { // INV-4
        val r = Rig(this); r.speaker.speakMs = 5000; r.controller.start(); runCurrent()
        final(r, "שלום")
        assertEquals(1, r.recognizer.active)
        r.outputs.value = OutputDevice.Wired; runCurrent()
        r.outputs.value = OutputDevice.Speaker; runCurrent()
        assertEquals(0, r.recognizer.active)
    }

    @Test fun briefBluetoothFlickerDoesNotPause() = runTest {
        val r = Rig(this, debounce = 1500); r.controller.start(); runCurrent()
        r.outputs.value = OutputDevice.Speaker; advanceTimeBy(500)
        r.outputs.value = OutputDevice.Bluetooth("Phonak"); advanceTimeBy(3000); runCurrent()
        assertEquals(SessionState.LISTENING, r.state)
        assertFalse(r.ui.disconnectAlert)
    }

    @Test fun lastingDisconnectPausesAfterDebounce() = runTest {
        val r = Rig(this, debounce = 1500); r.controller.start(); runCurrent()
        r.outputs.value = OutputDevice.Speaker; advanceTimeBy(1000)
        assertFalse(r.ui.disconnectAlert)
        advanceTimeBy(1000); runCurrent()
        assertTrue(r.ui.disconnectAlert)
    }

    @Test fun lowConfidencePhraseIsNotTranslatedAndIsLogged() = runTest {
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Final("ז'יקוטה", currentTime, -2.4f)); runCurrent()
        assertTrue(r.ui.items.isEmpty()); assertTrue(r.speaker.spoken.isEmpty())
        val line = r.log.utterances().single()
        assertEquals("low-confidence", line["failure"]); assertEquals(-2.4f, line["confidence"])
    }

    @Test fun confidentPhraseIsTranslatedAndConfidenceLogged() = runTest {
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Final("שלום", currentTime, -0.2f)); runCurrent()
        advanceTimeBy(1100); runCurrent()
        assertEquals(1, r.speaker.spoken.size)
        assertEquals(-0.2f, r.log.utterances().single()["confidence"])
    }

    @Test fun phraseInAnotherLanguageIsLoggedAndNeverTranslated() = runTest {
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Partial("ז'יקוטה")); runCurrent()
        r.recognizer.send(RecognitionEvent.Ignored("ז'יקוטה", "language:ru", -0.3f)); runCurrent()
        assertTrue(r.ui.items.isEmpty()); assertTrue(r.speaker.spoken.isEmpty())
        assertEquals("", r.ui.partial) // no stale Hebrew line left on screen
        val line = r.log.utterances().single()
        assertEquals("language:ru", line["failure"]); assertEquals(true, line["dropped"])
    }

    @Test fun detectedLanguageIsLoggedForTranslatedPhrases() = runTest {
        val r = Rig(this); r.controller.start(); runCurrent()
        r.recognizer.send(RecognitionEvent.Final("שלום", currentTime, -0.2f, "de")); runCurrent()
        advanceTimeBy(5000); runCurrent()
        assertEquals("de", r.log.utterances().single()["language"])
    }
}
