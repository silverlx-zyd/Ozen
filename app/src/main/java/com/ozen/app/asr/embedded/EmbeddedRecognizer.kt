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
) : HebrewRecognizer {
    @SuppressLint("MissingPermission") // RECORD_AUDIO is granted before the service starts
    override fun start(): Flow<RecognitionEvent> = channelFlow {
        val recognizer = try {
            OnlineRecognizer(config = EmbeddedModel.config(context, silenceSec()))
        } catch (e: Throwable) {
            send(RecognitionEvent.Error(-2, false, "модель не загрузилась: ${e.message}"))
            return@channelFlow
        }
        val langId: SpokenLanguageIdentification? = if (LanguageIdModel.present(context)) {
            runCatching { SpokenLanguageIdentification(config = LanguageIdModel.config(context)) }.getOrNull()
        } else null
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
            while (true) {
                ensureActive()
                val n = record.read(shorts, 0, shorts.size)
                if (n <= 0) { send(RecognitionEvent.Error(-3, true, "ошибка чтения микрофона")); return@channelFlow }
                val samples = FloatArray(n) { shorts[it] / 32768f }
                phrase.add(samples)
                stream.acceptWaveform(samples, SAMPLE_RATE)
                while (recognizer.isReady(stream)) recognizer.decode(stream)
                val result = recognizer.getResult(stream)
                val text = result.text.trim()
                if (text != lastText) {
                    lastText = text
                    lastActive = SystemClock.elapsedRealtime()
                    if (text.isNotEmpty()) send(RecognitionEvent.Partial(text))
                }
                if (recognizer.isEndpoint(stream)) {
                    if (text.isNotEmpty()) {
                        val conf = result.ysProbs.takeIf { it.isNotEmpty() }?.average()?.toFloat()
                        val audio = phrase.take()
                        val endedAt = lastActive
                        launch(Dispatchers.Default) {
                            val language = if (langId != null && audio.size >= MIN_LID_SAMPLES) langLock.withLock { identify(langId, audio) } else null
                            if (language == null || isHebrew(language)) send(RecognitionEvent.Final(text, endedAt, conf))
                            else send(RecognitionEvent.Ignored(text, "language:$language", conf))
                        }
                    }
                    phrase.clear()
                    recognizer.reset(stream)
                    lastText = ""
                }
            }
        } finally {
            inputRoute.set(null)
            runCatching { record.stop() }
            record.release()
            phrase.clear()
            stream.release()
            recognizer.release()
            // A running language check cannot be interrupted; wait for it before freeing the native model.
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { langLock.withLock { langId?.release() } }
        }
    }.flowOn(Dispatchers.Default)

    override fun stop() = Unit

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

    private companion object {
        const val SAMPLE_RATE = 16000
        const val MAX_PHRASE_SECONDS = 20
        const val MIN_LID_SAMPLES = SAMPLE_RATE / 2 // shorter than half a second: language is not reliable

        /** Whisper names Hebrew "he"; "yi" (Yiddish) is a frequent mislabel of Hebrew, so it passes too. */
        fun isHebrew(code: String) = code == "he" || code == "iw" || code == "yi"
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
