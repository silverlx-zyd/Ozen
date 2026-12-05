package com.ozen.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozen.app.OzenApp
import com.ozen.app.R
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.setup.ModelPackItem
import com.ozen.app.setup.DEFAULT_SILENCE
import com.ozen.app.setup.MAX_SILENCE
import com.ozen.app.setup.MIN_SILENCE
import com.ozen.app.setup.PackState
import com.ozen.app.translate.TranslatorEngine
import kotlinx.coroutines.launch

/** Prepare, the Hebrew check, engine choice and log export behind one Settings button (E05-REQ-10). */
@Composable
fun SetupScreen(app: OzenApp, onBack: () -> Unit) {
    val context = LocalContext.current
    val items by app.readiness.items.collectAsStateWithLifecycle()
    val engine by app.settings.engine.collectAsState(initial = app.engine)
    val translator by app.settings.translator.collectAsState(initial = app.translatorEngine)
    val silence by app.settings.silence.collectAsState(initial = app.silenceSec)
    val listenWhileSpeaking by app.settings.listenWhileSpeaking.collectAsState(initial = app.listenWhileSpeaking)
    val scope = rememberCoroutineScope()
    SetupContent(
        items = items, engine = engine, onBack = onBack,
        onPrepare = { app.appScope.launch { app.prepare() } },
        onVoiceSettings = { context.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
        onEngine = { scope.launch { app.settings.setEngine(it, manual = true) } },
        onExport = { exportLog(context, app) },
        translator = translator,
        onTranslator = { scope.launch { app.settings.setTranslator(it) } },
        silence = silence,
        onSilence = { scope.launch { app.settings.setSilence(it) } },
        listenWhileSpeaking = listenWhileSpeaking,
        onListenWhileSpeaking = { scope.launch { app.settings.setListenWhileSpeaking(it) } },
    )
}

/** Stateless setup screen, so it can be rendered in screenshot tests. */
@Composable
fun SetupContent(
    items: List<ModelPackItem>, engine: RecognizerEngine, onBack: () -> Unit, onPrepare: () -> Unit,
    onVoiceSettings: () -> Unit, onEngine: (RecognizerEngine) -> Unit, onExport: () -> Unit,
    translator: TranslatorEngine = TranslatorEngine.MLKIT, onTranslator: (TranslatorEngine) -> Unit = {},
    silence: Float = DEFAULT_SILENCE, onSilence: (Float) -> Unit = {},
    listenWhileSpeaking: Boolean = true, onListenWhileSpeaking: (Boolean) -> Unit = {},
) {
    val preparing = items.any { it.state == PackState.DOWNLOADING }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.setup_title), fontSize = 28.sp)
            TextButton(onClick = onBack) { Text(stringResource(R.string.back), fontSize = 18.sp) }
        }

        val hebrew = items.firstOrNull { it.id == "system-he" }
        if (hebrew != null) {
            Text(stringResource(R.string.hebrew_check), fontSize = 20.sp)
            Text(
                stringResource(when (hebrew.state) {
                    PackState.READY -> R.string.hebrew_yes
                    PackState.FAILED -> R.string.hebrew_no
                    else -> R.string.hebrew_not_yet
                }),
                fontSize = 22.sp, color = if (hebrew.state == PackState.READY) Color(0xFF1B7F3B) else Color(0xFFB00020),
            )
            if (hebrew.detail.isNotBlank()) Text(hebrew.detail, fontSize = 14.sp, color = Color.Gray)
        }

        items.filter { engine in it.engines && translator in it.translators }.forEach { item ->
            ItemRow(item)
            if (item.state == PackState.FAILED) {
                OutlinedButton(onClick = onPrepare, enabled = !preparing) {
                    Text(stringResource(R.string.retry), fontSize = 16.sp)
                }
            }
        }

        Button(onClick = onPrepare, enabled = !preparing, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.prepare), fontSize = 20.sp)
        }
        OutlinedButton(
            onClick = onVoiceSettings,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(R.string.open_voice_settings), fontSize = 18.sp) }

        Text(stringResource(R.string.engine_title), fontSize = 20.sp)
        EngineOption(RecognizerEngine.SYSTEM, R.string.engine_system, engine, onEngine)
        EngineOption(RecognizerEngine.EMBEDDED, R.string.engine_embedded, engine, onEngine)

        Text(stringResource(R.string.translator_title), fontSize = 20.sp)
        EngineOption(TranslatorEngine.MLKIT, R.string.translator_mlkit, translator, onTranslator)
        EngineOption(TranslatorEngine.NLLB, R.string.translator_nllb, translator, onTranslator)
        if (translator == TranslatorEngine.NLLB) Text(stringResource(R.string.translator_nllb_note), fontSize = 14.sp, color = Color.Gray)

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.listen_while_speaking), fontSize = 20.sp, modifier = Modifier.weight(1f))
            Switch(checked = listenWhileSpeaking, onCheckedChange = onListenWhileSpeaking)
        }
        Text(stringResource(R.string.listen_while_speaking_note), fontSize = 14.sp, color = Color.Gray)

        Text(stringResource(R.string.silence_title, String.format(java.util.Locale.US, "%.1f", silence)), fontSize = 20.sp)
        Slider(value = silence, valueRange = MIN_SILENCE..MAX_SILENCE, onValueChange = onSilence)
        Text(stringResource(R.string.silence_note), fontSize = 14.sp, color = Color.Gray)

        OutlinedButton(onClick = onExport, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.export_log), fontSize = 18.sp)
        }
    }
}

@Composable
private fun ItemRow(item: ModelPackItem) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(item.label, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Text(stringResource(stateText(item.state)), fontSize = 18.sp,
                color = when (item.state) { PackState.READY -> Color(0xFF1B7F3B); PackState.FAILED -> Color(0xFFB00020); else -> Color.Gray })
        }
        if (item.detail.isNotBlank() && item.id != "system-he") Text(item.detail, fontSize = 14.sp, color = Color.Gray)
    }
}

@Composable
private fun <T> EngineOption(value: T, label: Int, selected: T, onSelect: (T) -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected == value) { onSelect(value) }, verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected == value, onClick = { onSelect(value) })
        Text(stringResource(label), fontSize = 18.sp)
    }
}

private fun stateText(state: PackState) = when (state) {
    PackState.MISSING -> R.string.state_missing
    PackState.DOWNLOADING -> R.string.state_downloading
    PackState.READY -> R.string.state_ready
    PackState.FAILED -> R.string.state_failed
}

private fun exportLog(context: android.content.Context, app: OzenApp) {
    if (!app.logFile.exists()) {
        android.widget.Toast.makeText(context, R.string.no_log, android.widget.Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", app.logFile)
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
