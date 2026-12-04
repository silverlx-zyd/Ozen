package com.ozen.app.asr.embedded

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.SystemClock
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.ozen.app.asr.HebrewRecognizer
import com.ozen.app.asr.RecognitionEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flowOn

/**
 * Streaming Hebrew ASR on sherpa-onnx behind the same interface as the system engine (AD-3).
 * Audio goes from the phone mic straight into the model; nothing is written to storage (INV-3).
 */
class EmbeddedRecognizer(private val context: Context) : HebrewRecognizer {
    @SuppressLint("MissingPermission") // RECORD_AUDIO is granted before the service starts
    override fun start(): Flow<RecognitionEvent> = channelFlow {
        val recognizer = try {
            OnlineRecognizer(config = EmbeddedModel.config(context))
        } catch (e: Throwable) {
            send(RecognitionEvent.Error(-2, false, "модель не загрузилась: ${e.message}"))
            return@channelFlow
        }
        val minBuf = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, SAMPLE_RATE))
        val stream = recognizer.createStream()
        try {
            if (record.state != AudioRecord.STATE_INITIALIZED) {
                send(RecognitionEvent.Error(-3, true, "микрофон недоступен"))
                return@channelFlow
            }
            record.startRecording()
            val shorts = ShortArray(SAMPLE_RATE / 10) // 100 ms
            var lastText = ""
            var lastActive = SystemClock.elapsedRealtime()
            while (true) {
                ensureActive()
                val n = record.read(shorts, 0, shorts.size)
                if (n <= 0) { send(RecognitionEvent.Error(-3, true, "ошибка чтения микрофона")); return@channelFlow }
                stream.acceptWaveform(FloatArray(n) { shorts[it] / 32768f }, SAMPLE_RATE)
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
                        send(RecognitionEvent.Final(text, lastActive, conf))
                    }
                    recognizer.reset(stream)
                    lastText = ""
                }
            }
        } finally {
            runCatching { record.stop() }
            record.release()
            stream.release()
            recognizer.release()
        }
    }.flowOn(Dispatchers.Default)

    override fun stop() = Unit

    private companion object {
        const val SAMPLE_RATE = 16000
    }
}
