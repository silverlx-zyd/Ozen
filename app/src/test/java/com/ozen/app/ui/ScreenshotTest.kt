package com.ozen.app.ui

import android.graphics.Bitmap
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.audio.OutputDevice
import com.ozen.app.session.ItemStatus
import com.ozen.app.session.SessionState
import com.ozen.app.session.SessionUi
import com.ozen.app.session.TranslationItem
import com.ozen.app.setup.ModelPackItem
import com.ozen.app.setup.PackState
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the real screens to PNG files (build/screenshots) for review; no assertions on pixels. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h914dp-port-xxhdpi", application = android.app.Application::class)
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private fun shot(name: String, content: @Composable () -> Unit) {
        rule.setContent { MaterialTheme { content() } }
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(System.getProperty("ozen.screenshots") ?: "build/screenshots").also { it.mkdirs() }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val none = {}
    private val phrases = listOf(
        TranslationItem(1, "שלום, מה שלומך היום?", "Здравствуйте, как вы себя чувствуете сегодня?", ItemStatus.SPOKEN),
        TranslationItem(2, "יש לך כאבים בחזה?", "У вас есть боли в груди?", ItemStatus.SPOKEN),
        TranslationItem(3, "אני רוצה לשלוח אותך לבדיקת דם", "Я хочу направить вас на анализ крови", ItemStatus.QUEUED),
    )

    private fun main(ui: SessionUi, ready: Boolean = true, rate: Float = 1.0f) = @Composable {
        MainContent(ui, rate, ready, {}, none, none, none, none, none, none)
    }

    @Test fun mainLargeSystemFont() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.5f)
        shot("8-main-large-system-font", main(
            SessionUi(SessionState.LISTENING, phrases.take(2), "", OutputDevice.Speaker), rate = 1.0f))
    }

    @Test fun mainIdleNotReady() = shot("1-main-not-prepared", main(SessionUi(), ready = false))
    @Test fun mainIdleReady() = shot("2-main-ready", main(SessionUi()))
    @Test fun mainDoctorVisit() = shot("3-main-doctor-visit", main(
        SessionUi(SessionState.SPEAKING, phrases, "תקח את התרופה פעמיים", OutputDevice.Bluetooth("Phonak Audéo Sphere")), rate = 0.8f))
    @Test fun mainTranslationFailed() = shot("4-main-failure", main(
        SessionUi(SessionState.LISTENING, phrases.take(1) + TranslationItem(9, "משפט שלא תורגם", null, ItemStatus.FAILED),
            "", OutputDevice.Speaker, message = "Не удалось перевести фразу")))
    @Test fun mainDisconnect() = shot("5-main-hearing-aids-disconnected", main(
        SessionUi(SessionState.PAUSED, phrases.take(2), "", OutputDevice.Speaker, disconnectAlert = true)))

    @Test fun setupAllReady() = shot("6-setup-ready", {
        SetupContent(items(PackState.READY, "Иврит офлайн: ДА"), RecognizerEngine.SYSTEM, none, none, none, {}, none)
    })
    @Test fun setupNoHebrew() = shot("7-setup-no-hebrew-offline", {
        SetupContent(
            listOf(
                ModelPackItem("system-he", "Распознавание иврита (встроенное)", PackState.FAILED, "Иврит офлайн: НЕТ — встроенное распознавание его не поддерживает"),
                ModelPackItem("mlkit-he-ru", "Перевод иврит → русский", PackState.DOWNLOADING),
                ModelPackItem("tts-ru", "Русский голос (офлайн)", PackState.MISSING, "Установите русский голос: Настройки → Синтез речи → загрузить данные"),
            ), RecognizerEngine.SYSTEM, none, none, none, {}, none)
    })

    private fun items(state: PackState, hebrew: String) = listOf(
        ModelPackItem("system-he", "Распознавание иврита (встроенное)", state, hebrew),
        ModelPackItem("mlkit-he-ru", "Перевод иврит → русский", state),
        ModelPackItem("tts-ru", "Русский голос (офлайн)", state),
    )
}
