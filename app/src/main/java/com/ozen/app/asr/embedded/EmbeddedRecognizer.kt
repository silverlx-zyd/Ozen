package com.ozen.app.asr.embedded

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.SpokenLanguageIdentification
import com.ozen.app.asr.HebrewRecognizer
import com.ozen.app.asr.RecognitionEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Streaming Hebrew ASR on sherpa-onnx behind the same interface as the system engine (AD-3).
 *
 * The Hebrew model cannot tell that speech is not Hebrew, so each finished phrase is first checked by a
 * spoken-language model; only Hebrew goes on. Phrase audio is held in memory until then and never
 * written to storage (INV-3).
 */
class EmbeddedRecognizer(
    private val context: Context,
    private val silenceSec: () -> Float = { com.ozen.app.setup.DEFAULT_SILENCE },
    private val inputRoute: com.ozen.app.audio.InputRoute = com.ozen.app.audio.InputRoute(),
    /** True while Ozen's own voice plays; a phrase heard then must be positively identified as Hebrew. */
    private val playbackActive: () -> Boolean = { false },
) : HebrewRecognizer {
    @Volatile private var muted = false
    override val supportsMute = true
    override fun setMuted(muted: Boolean) { this.muted = muted }

    @SuppressLint("MissingPermission") // RECORD_AUDIO is granted before the service starts
    override fun start(): Flow<RecognitionEvent> = channelFlow {
        // Decoding must keep up with real time or the 4 s microphone buffer overflows and speech is lost;
        // translation runs on the same cores.
        val oldPriority = android.os.Process.getThreadPriority(android.os.Process.myTid())
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
        val recognizer = try {
            OnlineRecognizer(config = EmbeddedModel.config(context, silenceSec()))
        } catch (e: Throwable) {
            send(RecognitionEvent.Error(-2, false, "модель не загрузилась: ${e.message}"))
            return@channelFlow
        }
        val langId: SpokenLanguageIdentification? = if (LanguageIdModel.present(context)) {
            runCatching { SpokenLanguageIdentification(config = LanguageIdModel.config(context)) }.getOrNull()
        } else null
        val voices: com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor? = if (SpeakerModel.present(context)) {
            runCatching { com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor(config = SpeakerModel.config(context)) }.getOrNull()
        } else null
        val tracker = com.ozen.app.speaker.SpeakerTracker()
        val langLock = Mutex() // the identifier is used from background coroutines, one at a time
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, SAMPLE_RATE * 2 * 4))
        val stream = recognizer.createStream()
        val phrase = PhraseAudio(MAX_PHRASE_SECONDS * SAMPLE_RATE)
        try {
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                send(RecognitionEvent.Error(-3, true, "микрофон недоступен"))
                return@channelFlow
            }
            val routing = android.media.AudioRecord.OnRoutingChangedListener { r ->
                inputRoute.set(r.routedDevice?.let { com.ozen.app.audio.classifyInput(it.type, it.productName?.toString().orEmpty()) })
            }
            record.addOnRoutingChangedListener(routing, android.os.Handler(android.os.Looper.getMainLooper()))
            record.startRecording()
            inputRoute.set(record.routedDevice?.let { com.ozen.app.audio.classifyInput(it.type, it.productName?.toString().orEmpty()) })
            val shorts = ShortArray(SAMPLE_RATE / 10) // 100 ms
            var lastText = ""
            var lastActive = SystemClock.elapsedRealtime()
            var quietSamples = 0 // audio since the text last changed
            var utterSamples = 0 // audio since the phrase began
            var wasMuted = false
            var overlapsPlayback = false
            val forceAfter = (maxOf(FORCE_ENDPOINT_MIN_S, silenceSec() * 2) * SAMPLE_RATE).toInt()
            while (true) {
                ensureActive()
                val n = record.read(shorts, 0, shorts.size)
                if (n <= 0) { send(RecognitionEvent.Error(-3, true, "ошибка чтения микрофона")); return@channelFlow }
                if (muted) { // our own speech is playing: keep reading so the buffer never overflows, but hear nothing
                    if (!wasMuted) { wasMuted = true; phrase.clear(); recognizer.reset(stream); lastText = ""; quietSamples = 0; utterSamples = 0; overlapsPlayback = false }
                    continue
                }
                wasMuted = false
                if (playbackActive()) overlapsPlayback = true
                val samples = FloatArray(n) { shorts[it] / 32768f }
                phrase.add(samples)
                if (lastText.isNotEmpty()) utterSamples += n
                stream.acceptWaveform(samples, SAMPLE_RATE)
                while (recognizer.isReady(stream)) recognizer.decode(stream)
                val result = recognizer.getResult(stream)
                val text = result.text.trim()
                if (text != lastText) {
                    lastText = text
                    lastActive = SystemClock.elapsedRealtime()
                    quietSamples = 0
                    if (text.isNotEmpty()) send(RecognitionEvent.Partial(text))
                } else quietSamples += n
                // Safety net: if the model never signals the end of a phrase (noise, a stall), end it ourselves.
                // Continuous speech (counting, a long story) never pauses: cut it at a short gap after SOFT_CUT_S, or at MAX_CUT_S regardless.
                val longRun = text.isNotEmpty() && (utterSamples >= MAX_CUT_S * SAMPLE_RATE ||
                    (utterSamples >= SOFT_CUT_S * SAMPLE_RATE && quietSamples >= SAMPLE_RATE / 3))
                if (recognizer.isEndpoint(stream) || longRun || (text.isNotEmpty() && quietSamples >= forceAfter)) {
                    if (text.isNotEmpty()) {
                        val conf = result.ysProbs.takeIf { it.isNotEmpty() }?.average()?.toFloat()
                        val audio = phrase.take()
                        val endedAt = lastActive
                        val echoRisk = overlapsPlayback
                        launch(Dispatchers.Default) {
                            val language = if (langId != null && audio.size >= MIN_LID_SAMPLES) langLock.withLock { identify(langId, audio) } else null
                            val reason = ignoreReason(language, echoRisk)
                            val speaker = if (reason == null && voices != null && audio.size >= MIN_VOICE_SAMPLES) langLock.withLock { voiceOf(voices, tracker, audio) } else null
                            if (reason == null) send(RecognitionEvent.Final(text, endedAt, conf, language, speaker))
                            else send(RecognitionEvent.Ignored(text, reason, conf))
                        }
                    }
                    phrase.clear()
                    recognizer.reset(stream)
                    lastText = ""
                    quietSamples = 0
                    utterSamples = 0
                    overlapsPlayback = false
                }
            }
        } finally {
            android.os.Process.setThreadPriority(oldPriority)
            inputRoute.set(null)
            runCatching { record.stop() }
            record.release()
            phrase.clear()
            stream.release()
            recognizer.release()
            // A running language check cannot be interrupted; wait for it before freeing the native model.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { langLock.withLock { langId?.release(); voices?.release() } }
        }
    }.flowOn(Dispatchers.Default)

    override fun stop() = Unit

    private fun voiceOf(ex: com.k2fsa.sherpa.onnx.SpeakerEmbeddingExtractor, tracker: com.ozen.app.speaker.SpeakerTracker, audio: FloatArray): Int? = try {
        val s = ex.createStream()
        try {
            s.acceptWaveform(audio, SAMPLE_RATE)
            s.inputFinished()
            if (ex.isReady(s)) tracker.assign(ex.compute(s)) else null
        } finally {
            s.release()
        }
    } catch (e: Throwable) {
        null // a failed voice print only means no label
    }

    private fun identify(id: SpokenLanguageIdentification, audio: FloatArray): String? = try {
        id.createStream().let { s ->
            try {
                s.acceptWaveform(audio, SAMPLE_RATE)
                id.compute(s).trim().lowercase().ifEmpty { null }
            } finally {
                s.release()
            }
        }
    } catch (e: Throwable) {
        null // if the check itself fails, do not block recognition
    }

    companion object {
        const val SAMPLE_RATE = 16000
        const val MAX_PHRASE_SECONDS = 20
        const val FORCE_ENDPOINT_MIN_S = 2.0f
        const val SOFT_CUT_S = 5
        const val MAX_CUT_S = 9
        const val MIN_VOICE_SAMPLES = SAMPLE_RATE // under a second there is too little voice to tell
        const val MIN_LID_SAMPLES = SAMPLE_RATE / 2 // shorter than half a second: language is not reliable

        /** Whisper names Hebrew "he"; "yi" (Yiddish) is a frequent mislabel of Hebrew, so it passes too. */
        fun isHebrew(code: String) = code == "he" || code == "iw" || code == "yi"

        /** Cyrillic Slavic languages: what Russian speech (ours or anyone's) is most often labelled as. */
        private val RUSSIAN_LIKE = setOf("ru", "uk", "be", "bg", "sr", "mk")

        /**
         * Why a phrase must not be translated, or null. The Whisper-tiny language check is too weak to demand
         * "Hebrew" (on real Hebrew phrases it answers de, el, tl, nl ...: every phrase would be dropped), so it is
         * only a veto for Russian-like speech, which is what Ozen must never translate as Hebrew.
         */
        fun ignoreReason(language: String?, overlapsPlayback: Boolean): String? = when {
            language == null || language !in RUSSIAN_LIKE -> null
            overlapsPlayback -> "echo:$language"
            else -> "language:$language"
        }
    }
}

/** Audio of the phrase being spoken, kept in memory only, capped so a long monologue cannot grow it. */
internal class PhraseAudio(private val cap: Int) {
    private var buf = FloatArray(0)
    private var len = 0

    fun add(samples: FloatArray) {
        val room = cap - len
        if (room <= 0) return
        val n = minOf(room, samples.size)
        if (len + n > buf.size) buf = buf.copyOf(maxOf(buf.size * 2, len + n, 16000))
        System.arraycopy(samples, 0, buf, len, n)
        len += n
    }

    fun take(): FloatArray = buf.copyOf(len)
    fun clear() { len = 0 }
}
