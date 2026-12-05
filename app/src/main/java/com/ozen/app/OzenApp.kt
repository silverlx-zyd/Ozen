package com.ozen.app

import android.app.Application
import android.os.SystemClock
import com.ozen.app.asr.HebrewRecognizer
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.asr.SystemRecognizer
import com.ozen.app.asr.embedded.EmbeddedModelSource
import com.ozen.app.asr.embedded.EmbeddedRecognizer
import com.ozen.app.audio.AndroidOutputMonitor
import com.ozen.app.log.FileSessionLog
import com.ozen.app.session.SessionController
import com.ozen.app.setup.MlKitSource
import com.ozen.app.setup.Readiness
import com.ozen.app.setup.RussianVoiceSource
import com.ozen.app.setup.Settings
import com.ozen.app.setup.SystemRecognizerSource
import com.ozen.app.setup.DEFAULT_RATE
import com.ozen.app.setup.DEFAULT_SILENCE
import com.ozen.app.speech.TtsSpeaker
import com.ozen.app.translate.MlKitTranslator
import com.ozen.app.translate.SwitchingTranslator
import com.ozen.app.translate.TranslatorEngine
import com.ozen.app.translate.nllb.NllbModel
import com.ozen.app.translate.nllb.NllbSource
import com.ozen.app.translate.nllb.NllbTranslator
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** Wires the single-module app together (AD-1). One controller for the whole process. */
class OzenApp : Application() {
    /** The controller runs on the main thread, so its state needs no locking. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var settings: Settings
    lateinit var readiness: Readiness
    lateinit var controller: SessionController
    lateinit var logFile: File

    @Volatile var speechRate: Float = DEFAULT_RATE
    @Volatile var engine: RecognizerEngine = RecognizerEngine.SYSTEM
    val inputRoute = com.ozen.app.audio.InputRoute()
    @Volatile var listenWhileSpeaking: Boolean = true
    @Volatile var silenceSec: Float = DEFAULT_SILENCE
    @Volatile var translatorEngine: TranslatorEngine = TranslatorEngine.MLKIT
    lateinit var nllb: NllbTranslator
        private set

    override fun onCreate() {
        super.onCreate()
        settings = Settings(this)
        settings.speechRate.onEach { speechRate = it }.launchIn(appScope)
        settings.engine.onEach { engine = it }.launchIn(appScope)
        settings.silence.onEach { silenceSec = it }.launchIn(appScope)
        settings.listenWhileSpeaking.onEach { listenWhileSpeaking = it }.launchIn(appScope)
        nllb = NllbTranslator(NllbModel.dir(this))
        settings.translator.onEach { chosen ->
            translatorEngine = chosen
            // About a gigabyte of native memory: load it ahead of the first phrase, free it when not chosen.
            if (chosen == TranslatorEngine.NLLB) warmUpNllb() else appScope.launch(Dispatchers.Default) { nllb.release() }
        }.launchIn(appScope)

        logFile = File(filesDir, "session-log.jsonl")
        readiness = Readiness(listOf(
            SystemRecognizerSource(this), MlKitSource(), RussianVoiceSource(this),
        ) + EmbeddedModelSource(this) + com.ozen.app.asr.embedded.LanguageIdSource(this) + com.ozen.app.asr.embedded.SpeakerSource(this) + NllbSource(this))
        val outputs = AndroidOutputMonitor(this)
        val system = SystemRecognizer(this) { silenceSec }
        val embedded = EmbeddedRecognizer(this, { silenceSec }, inputRoute) { controller.isSpeaking }
        controller = SessionController(
            scope = appScope,
            recognizer = { recognizerFor(engine, system, embedded) },
            translator = SwitchingTranslator({ translatorEngine }, MlKitTranslator(), nllb),
            speaker = TtsSpeaker(this),
            outputs = outputs.device,
            log = FileSessionLog(logFile),
            speechRate = { speechRate },
            // Only the own engine (with its language check) can tell our Russian from Hebrew, so only then stay open.
            gateMic = { !(listenWhileSpeaking && engine == RecognizerEngine.EMBEDDED && com.ozen.app.asr.embedded.LanguageIdModel.present(this)) },
            now = { SystemClock.elapsedRealtime() },
        )
        appScope.launch { refreshReadiness() }
    }

    suspend fun refreshReadiness() {
        readiness.refresh()
        autoSelectEngine()
    }

    suspend fun prepare() {
        readiness.prepare(engine, translatorEngine)
        autoSelectEngine()
        if (translatorEngine == TranslatorEngine.NLLB) warmUpNllb()
    }

    private fun warmUpNllb() {
        if (!NllbModel.present(this)) return
        // A failed load is reported by the first translation (INV-5); here it must not crash the app.
        appScope.launch(Dispatchers.Default) { runCatching { nllb.warmUp() } }
    }

    private suspend fun autoSelectEngine() {
        val hebrew = readiness.items.value.firstOrNull { it.id == "system-he" }?.state
        val next = com.ozen.app.setup.engineAfterCheck(engine, hebrew, settings.engineChosenManually.first())
        if (next != engine) settings.setEngine(next, manual = false)
    }

    private fun recognizerFor(engine: RecognizerEngine, system: HebrewRecognizer, embedded: HebrewRecognizer): HebrewRecognizer =
        when (engine) {
            RecognizerEngine.SYSTEM -> system
            RecognizerEngine.EMBEDDED -> embedded
        }
}
