package com.ozen.app.session

import com.ozen.app.asr.HebrewRecognizer
import com.ozen.app.asr.RecognitionEvent
import com.ozen.app.audio.OutputDevice
import com.ozen.app.log.SessionLog
import com.ozen.app.speech.Speaker
import com.ozen.app.translate.Translator
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ItemStatus { TRANSLATING, QUEUED, SPOKEN, DROPPED, FAILED }

data class TranslationItem(
    val id: Int,
    val hebrew: String,
    val russian: String? = null,
    val status: ItemStatus = ItemStatus.TRANSLATING,
    /** Who spoke (1, 2 ...), when the engine could tell; numbers last for one session. */
    val speaker: Int? = null,
)

data class SessionUi(
    val state: SessionState = SessionState.IDLE,
    val items: List<TranslationItem> = emptyList(),
    val partial: String = "",
    val output: OutputDevice = OutputDevice.Speaker,
    val message: String? = null,
    val disconnectAlert: Boolean = false,
)

/** A translation that has not come back after this long is reported as failed instead of leaving silence. */
const val TRANSLATE_TIMEOUT_MS = 45_000L

const val DEFAULT_MIN_CONFIDENCE = -0.9f

/** User-facing Russian texts of the controller; kept here so JVM tests need no Android resources. */
object Texts {
    const val TRANSLATION_FAILED = "Не удалось перевести фразу"
    const val SPEECH_FAILED = "Не удалось озвучить перевод"
    const val RECOGNITION_FAILED = "Распознавание остановлено из-за ошибки"
}

/**
 * The only owner of [SessionState] (AD-5). Engines report events; this class decides state,
 * the mic gate (INV-4), the speech backlog (AD-6), hearing-aid disconnect handling and logging.
 */
class SessionController(
    private val scope: CoroutineScope,
    private val recognizer: () -> HebrewRecognizer,
    private val translator: Translator,
    private val speaker: Speaker,
    private val outputs: StateFlow<OutputDevice>,
    private val log: SessionLog,
    private val speechRate: () -> Float,
    private val now: () -> Long,
    private val restartDelayMs: Long = 300,
    private val disconnectDebounceMs: Long = 1500,
    /** Phrases the engine is less sure about than this are not translated; a starting value, tuned from the log. */
    private val minConfidence: Float = DEFAULT_MIN_CONFIDENCE,
    /** False when the recognizer itself can tell Ozen's own Russian speech from Hebrew; then the mic stays open (INV-4). */
    private val gateMic: () -> Boolean = { true },
) {
    private val _ui = MutableStateFlow(SessionUi(output = outputs.value))
    val ui: StateFlow<SessionUi> = _ui.asStateFlow()

    private var active = false
    private var micOpen = true
    private var recognitionJob: Job? = null
    private var speechJob: Job? = null
    private var outputJob: Job? = null
    private var nextId = 1
    private val queue = ArrayDeque<TranslationItem>()
    private var sawBluetooth = false
    private var sessionStart = 0L
    private var touches = 0
    private var restarts = 0
    private var sessionId = 0
    private var micGatedBySpeech = false
    private var disconnectJob: Job? = null

    fun start() {
        if (active) return
        active = true
        sessionId++
        micOpen = true
        micGatedBySpeech = false
        sawBluetooth = outputs.value is OutputDevice.Bluetooth
        sessionStart = now()
        touches = 0
        restarts = 0
        _ui.update { it.copy(state = SessionState.LISTENING, message = null, disconnectAlert = false, partial = "") }
        outputJob = scope.launch { outputs.collect { onOutput(it) } }
        speechJob = scope.launch { speechLoop() }
        openMic()
    }

    fun stop() {
        if (!active) return
        endSession()
    }

    /** Clear removes shown Translations; allowed once the Session is stopped or idle. */
    fun clear() {
        touch()
        queue.clear()
        _ui.update {
            it.copy(items = emptyList(), partial = "", message = null,
                state = if (it.state == SessionState.STOPPED) SessionState.IDLE else it.state)
        }
    }

    /** The user pressed something during a Session; counted for hands-free measurement. */
    fun touch() {
        if (active) touches++
    }

    fun continueOnSpeaker() {
        touch()
        if (!active || !_ui.value.disconnectAlert) return
        _ui.update { it.copy(disconnectAlert = false) }
        resume()
    }

    fun stopFromAlert() {
        touch()
        stop()
    }

    private fun endSession() {
        active = false
        micMuted = false
        recognitionJob?.cancel(); recognitionJob = null
        speechJob?.cancel(); speechJob = null
        outputJob?.cancel(); outputJob = null
        speaker.stop()
        disconnectJob?.cancel(); disconnectJob = null
        pending.clear()
        queue.clear()
        log.append(mapOf("type" to "session", "start" to sessionStart, "end" to now(),
            "touches" to touches, "restarts" to restarts))
        _ui.update { it.copy(state = SessionState.STOPPED, partial = "", disconnectAlert = false,
            items = it.items.map { i -> if (i.status == ItemStatus.QUEUED || i.status == ItemStatus.TRANSLATING) i.copy(status = ItemStatus.DROPPED) else i }) }
    }

    private fun onOutput(device: OutputDevice) {
        _ui.update { it.copy(output = device) }
        if (device is OutputDevice.Bluetooth) {
            disconnectJob?.cancel(); disconnectJob = null
            sawBluetooth = true
            if (_ui.value.disconnectAlert) { // E03-REQ-12
                _ui.update { it.copy(disconnectAlert = false) }
                resume()
            }
            return
        }
        // INV-4: the output moved to the phone speaker while Russian is playing; close the mic now.
        if (gatesMic(device) && _ui.value.state == SessionState.SPEAKING && micOpen) {
            micGatedBySpeech = true; micOpen = false; closeMic()
            _ui.update { it.copy(state = SessionState.PAUSED) }
        }
        if (sawBluetooth && !_ui.value.disconnectAlert && active && disconnectJob == null) {
            // E03-REQ-06, E03-REQ-10: hearing aids went away. Wait briefly: routes flicker during reconnects.
            disconnectJob = scope.launch {
                delay(disconnectDebounceMs)
                disconnectJob = null
                if (active && outputs.value !is OutputDevice.Bluetooth) {
                    sawBluetooth = false
                    pause()
                    _ui.update { it.copy(disconnectAlert = true) }
                }
            }
        }
    }

    private fun gatesMic(device: OutputDevice) = gateMic() && (device is OutputDevice.Speaker || device is OutputDevice.Other)

    /** True while Ozen's own voice is playing; the recognizer treats phrases heard then with extra suspicion. */
    val isSpeaking: Boolean get() = _ui.value.state == SessionState.SPEAKING

    private fun pause() {
        micGatedBySpeech = false
        micOpen = false
        micMuted = false
        recognitionJob?.cancel(); recognitionJob = null
        speechJob?.cancel(); speechJob = null
        speaker.stop()
        _ui.update { it.copy(state = SessionState.PAUSED, partial = "") }
    }

    private fun resume() {
        micOpen = true
        _ui.update { it.copy(state = SessionState.LISTENING) }
        if (speechJob == null) speechJob = scope.launch { speechLoop() }
        openMic()
    }

    private fun openMic() {
        if (!active) return
        if (recognitionJob != null) { // kept running while muted
            if (micMuted) { micMuted = false; currentRecognizer?.setMuted(false) }
            return
        }
        recognitionJob = scope.launch { recognitionLoop() }
    }

    private fun closeMic() {
        val r = currentRecognizer
        if (r != null && r.supportsMute && recognitionJob != null) {
            r.setMuted(true); micMuted = true // stays loaded: no lost speech, no model reload per phrase
        } else {
            recognitionJob?.cancel(); recognitionJob = null
        }
        _ui.update { it.copy(partial = "") }
    }

    private var currentRecognizer: HebrewRecognizer? = null
    private var micMuted = false

    private suspend fun recognitionLoop() {
        while (active) {
            var fatal: RecognitionEvent.Error? = null
            try {
                val r = recognizer()
                currentRecognizer = r
                r.setMuted(micMuted)
                r.start().collect { event ->
                    when (event) {
                        is RecognitionEvent.Partial -> if (micOpen) _ui.update { it.copy(partial = event.text) }
                        is RecognitionEvent.Final -> if (micOpen) onFinal(event)
                        is RecognitionEvent.Ignored -> if (micOpen) {
                            _ui.update { it.copy(partial = "") } // the phrase is over; do not leave its Hebrew hanging on screen
                            log.append(mapOf("type" to "utterance", "hebrew" to event.text, "dropped" to true,
                                "failure" to event.reason, "confidence" to event.confidence, "final" to now()))
                        }
                        is RecognitionEvent.Error -> if (!event.recoverable) fatal = event else throw StopRecognition
                    }
                    if (fatal != null) throw StopRecognition
                }
            } catch (_: StopRecognition) {
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                fatal = RecognitionEvent.Error(-1, false, e.message.orEmpty())
            }
            fatal?.let { failSession(it); return }
            restarts++ // E02-REQ-05: recognizer ended or recoverable error
            delay(restartDelayMs)
        }
    }

    private object StopRecognition : RuntimeException() {
        private fun readResolve(): Any = StopRecognition
        override fun fillInStackTrace(): Throwable = this
    }

    private fun failSession(error: RecognitionEvent.Error) {
        val reason = if (error.message.isNotBlank()) "${Texts.RECOGNITION_FAILED}: ${error.message}" else Texts.RECOGNITION_FAILED
        endSession()
        _ui.update { it.copy(message = reason) }
    }

    private fun onFinal(event: RecognitionEvent.Final) {
        val text = event.text.trim()
        if (text.isEmpty()) return // empty ASR results are dropped (spine, AI boundaries)
        val confidence = event.confidence
        if (confidence != null && confidence < minConfidence) {
            _ui.update { it.copy(partial = "") } // the phrase is over; do not leave its Hebrew hanging on screen
            // Low-confidence results are dropped, not translated (spine, AI boundaries): often speech in another language.
            log.append(mapOf("type" to "utterance", "hebrew" to text, "dropped" to true, "failure" to "low-confidence",
                "confidence" to confidence, "final" to now()))
            return
        }
        val item = TranslationItem(id = nextId++, hebrew = text, speaker = event.speaker)
        confidences[item.id] = confidence
        languages[item.id] = event.language
        val finalAt = now()
        _ui.update { it.copy(items = it.items + item, partial = "") }
        val mine = sessionId
        scope.launch { translateAndQueue(item, event.endedAtMs, finalAt, mine) }
    }

    private suspend fun translateAndQueue(item: TranslationItem, speechEnd: Long, finalAt: Long, mine: Int) {
        val russian = try {
            withTimeoutOrNull(TRANSLATE_TIMEOUT_MS) { translator.translate(item.hebrew) }
                ?: throw IllegalStateException("translation timed out") // never a silent hang (INV-5)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (mine != sessionId) return
            setItem(item.id) { it.copy(status = ItemStatus.FAILED) }
            _ui.update { it.copy(message = Texts.TRANSLATION_FAILED) }
            log.append(utteranceLog(item, null, speechEnd, finalAt, null, null, null, false, "translation") + mapOf("error" to e.message))
            return
        }
        if (!active || mine != sessionId) return
        val queued = item.copy(russian = russian, status = ItemStatus.QUEUED)
        setItem(item.id) { queued }
        pending[item.id] = Timing(speechEnd, finalAt, now())
        queue.addLast(queued)
        while (queue.size > 2) { // E02-REQ-09: drop oldest unspoken
            val dropped = queue.removeFirst()
            setItem(dropped.id) { it.copy(status = ItemStatus.DROPPED) }
            val t = pending.remove(dropped.id)
            log.append(utteranceLog(dropped, dropped.russian, t?.speechEnd, t?.finalAt, t?.translatedAt, null, null, true, null)
                + mapOf("queueLength" to queue.size + 1))
        }
        wake.update { it + 1 }
    }

    private data class Timing(val speechEnd: Long, val finalAt: Long, val translatedAt: Long)
    private val pending = HashMap<Int, Timing>()
    private val confidences = HashMap<Int, Float?>()
    private val languages = HashMap<Int, String?>()
    private val wake = MutableStateFlow(0)

    private suspend fun speechLoop() {
        while (active) {
            val waiting = queue.size
            val item = queue.removeFirstOrNull()
            if (item == null) {
                val seen = wake.value
                wake.first { it != seen }
                continue
            }
            val base = speechRate()
            val rate = if (waiting > 1) base * 1.3f else base // E02-REQ-08
            if (gatesMic(outputs.value)) { // INV-4
                micGatedBySpeech = true; micOpen = false; closeMic()
                _ui.update { it.copy(state = SessionState.PAUSED) }
            } else {
                _ui.update { it.copy(state = SessionState.SPEAKING) }
            }
            var ttsStart: Long? = null
            var failed = false
            try {
                speaker.speak(item.russian.orEmpty(), rate) { ttsStart = now() }
            } catch (e: CancellationException) {
                if (active) queue.addFirst(item) // paused mid-speech: speak it again on resume
                throw e
            } catch (e: Exception) {
                failed = true
                _ui.update { it.copy(message = Texts.SPEECH_FAILED) }
            }
            val ttsEnd = now()
            val t = pending.remove(item.id)
            setItem(item.id) { it.copy(status = if (failed) ItemStatus.FAILED else ItemStatus.SPOKEN) }
            log.append(utteranceLog(item, item.russian, t?.speechEnd, t?.finalAt, t?.translatedAt, ttsStart, ttsEnd, false,
                if (failed) "speech" else null))
            if (!active) return
            if (micGatedBySpeech) { micGatedBySpeech = false; micOpen = true; openMic() } // E03-REQ-09
            _ui.update { it.copy(state = SessionState.LISTENING) }
        }
    }

    private fun utteranceLog(
        item: TranslationItem, russian: String?, speechEnd: Long?, finalAt: Long?, translatedAt: Long?,
        ttsStart: Long?, ttsEnd: Long?, dropped: Boolean, failure: String?,
    ): Map<String, Any?> = mapOf(
        "type" to "utterance", "id" to item.id, "hebrew" to item.hebrew, "russian" to russian,
        "speechEnd" to speechEnd, "final" to finalAt, "translated" to translatedAt,
        "ttsStart" to ttsStart, "ttsEnd" to ttsEnd,
        "lagMs" to if (speechEnd != null && ttsStart != null) ttsStart - speechEnd else null,
        "device" to deviceName(_ui.value.output), "dropped" to dropped, "failure" to failure,
        "confidence" to confidences[item.id], "language" to languages[item.id], "speaker" to item.speaker, "translator" to translator.name,
    )

    private fun deviceName(d: OutputDevice) = when (d) {
        is OutputDevice.Bluetooth -> "bluetooth:${d.name}"
        OutputDevice.Speaker -> "speaker"
        OutputDevice.Wired -> "wired"
        OutputDevice.Other -> "other"
    }

    private fun setItem(id: Int, f: (TranslationItem) -> TranslationItem) =
        _ui.update { s -> s.copy(items = s.items.map { if (it.id == id) f(it) else it }) }
}
