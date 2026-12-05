package com.ozen.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ozen.app.OzenApp
import com.ozen.app.R
import com.ozen.app.audio.ActiveInput
import com.ozen.app.audio.InputKind
import com.ozen.app.audio.OutputDevice
import com.ozen.app.session.ItemStatus
import com.ozen.app.session.ListeningService
import com.ozen.app.session.SessionUi
import com.ozen.app.session.SessionState
import com.ozen.app.session.TranslationItem
import com.ozen.app.setup.MAX_RATE
import com.ozen.app.setup.MIN_RATE
import kotlinx.coroutines.launch
import java.util.Locale

/** Russian at least 28 sp, Hebrew at least 18 sp; sp sizes follow the system font scale (E05-REQ-03). */
val RUSSIAN_TEXT_SIZE = 28.sp
val HEBREW_TEXT_SIZE = 18.sp

@Composable
fun MainScreen(app: OzenApp, onStart: () -> Unit, onSettings: () -> Unit) {
    val ui by app.controller.ui.collectAsStateWithLifecycle()
    val items by app.readiness.items.collectAsStateWithLifecycle()
    val rate by app.settings.speechRate.collectAsState(initial = 1.0f)
    val engine by app.settings.engine.collectAsState(initial = app.engine)
    val scope = rememberCoroutineScope()
    val input by app.inputRoute.device.collectAsStateWithLifecycle()
    val nllbState by app.nllb.state.collectAsStateWithLifecycle()
    val translator by app.settings.translator.collectAsState(initial = app.translatorEngine)
    val ready = items.isNotEmpty() && app.readiness.isReady(engine, translator)
    MainContent(
        ui = ui, rate = rate, ready = ready, input = input,
        modelNote = if (translator == com.ozen.app.translate.TranslatorEngine.NLLB) nllbNote(nllbState) else null,
        onRate = { scope.launch { app.settings.setSpeechRate(it) } },
        onRateFinished = { app.controller.touch() },
        onStartStop = { if (ui.state != SessionState.IDLE && ui.state != SessionState.STOPPED) ListeningService.stop(app) else onStart() },
        onClear = { app.controller.clear() },
        onSettings = { app.controller.touch(); onSettings() },
        onContinueOnSpeaker = { app.controller.continueOnSpeaker() },
        onStopFromAlert = { app.controller.stopFromAlert() },
    )
}

/** Stateless main screen, so it can be rendered in screenshot tests. */
@Composable
fun MainContent(
    ui: SessionUi, rate: Float, ready: Boolean,
    onRate: (Float) -> Unit, onRateFinished: () -> Unit, onStartStop: () -> Unit, onClear: () -> Unit,
    onSettings: () -> Unit, onContinueOnSpeaker: () -> Unit, onStopFromAlert: () -> Unit,
    input: ActiveInput? = null, modelNote: ModelNote? = null,
) {
    val running = ui.state != SessionState.IDLE && ui.state != SessionState.STOPPED
    val list = rememberLazyListState()

    // E05-REQ-04: scroll to the newest Translation.
    LaunchedEffect(ui.items.size, ui.partial) {
        val last = ui.items.size - 1 + if (ui.partial.isNotEmpty()) 1 else 0
        if (last >= 0) list.animateScrollToItem(last)
    }

    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.output_label, outputName(ui.output)), fontSize = 18.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onSettings) { Text(stringResource(R.string.settings), fontSize = 18.sp, maxLines = 1, softWrap = false) }
        }
        input?.let {
            // A Bluetooth microphone puts the hearing aids into call mode: say so in red.
            Text(stringResource(R.string.input_label, inputName(it)), fontSize = 16.sp,
                color = if (it.kind == InputKind.BLUETOOTH) Color(0xFFB00020) else Color.Gray)
        }
        modelNote?.let {
            Text(it.text, fontSize = 16.sp, color = if (it.error) Color(0xFFB00020) else Color.Gray)
        }
        ui.message?.let {
            Text(it, color = Color(0xFFB00020), fontSize = 20.sp, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (ui.items.isEmpty() && ui.partial.isEmpty()) {
                item {
                    Text(
                        if (running) stringResource(R.string.listening)
                        else if (!ready) stringResource(R.string.not_ready) else stringResource(R.string.idle_hint),
                        fontSize = RUSSIAN_TEXT_SIZE, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(ui.items, key = { it.id }) { TranslationRow(it) }
            if (ui.partial.isNotEmpty()) item { HebrewText(ui.partial, Color.Gray) }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
            Text(stringResource(R.string.speed, String.format(Locale.US, "%.1f", rate)), fontSize = 18.sp)
            Slider(value = rate, valueRange = MIN_RATE..MAX_RATE, onValueChange = onRate, onValueChangeFinished = onRateFinished)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onStartStop,
                    enabled = running || ready,
                    modifier = Modifier.weight(3f).heightIn(min = 72.dp),
                ) { Text(stringResource(if (running) R.string.stop else R.string.start), fontSize = 28.sp) }
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.weight(2f).heightIn(min = 72.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) { Text(stringResource(R.string.clear), fontSize = 18.sp, maxLines = 1, softWrap = false) }
            }
        }
    }

    if (ui.disconnectAlert) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.disconnect_title), fontSize = 24.sp) },
            text = { Text(stringResource(R.string.disconnect_text), fontSize = 20.sp) },
            confirmButton = { Button(onClick = { onContinueOnSpeaker() }) { Text(stringResource(R.string.continue_on_speaker)) } },
            dismissButton = { TextButton(onClick = { onStopFromAlert() }) { Text(stringResource(R.string.stop)) } },
        )
    }
}

@Composable
private fun TranslationRow(item: TranslationItem) {
    Column(Modifier.fillMaxWidth()) {
        item.speaker?.let { n ->
            Text(stringResource(R.string.speaker_label, n), fontSize = 14.sp, color = speakerColor(n))
        }
        val russian = item.russian
        if (russian == null && item.status == ItemStatus.TRANSLATING) {
            Text(stringResource(R.string.translating), fontSize = RUSSIAN_TEXT_SIZE, color = Color.Gray)
        }
        if (russian != null) {
            Text(russian, fontSize = RUSSIAN_TEXT_SIZE, lineHeight = 36.sp,
                color = if (item.status == ItemStatus.DROPPED) Color.Gray else MaterialTheme.colorScheme.onSurface)
        }
        HebrewText(item.hebrew, if (item.status == ItemStatus.FAILED) Color(0xFFB00020) else Color.Gray)
    }
}

private val SPEAKER_COLORS = listOf(0xFF1565C0, 0xFFC62828, 0xFF2E7D32, 0xFF6A1B9A, 0xFFEF6C00, 0xFF00838F)
private fun speakerColor(n: Int) = Color(SPEAKER_COLORS[(n - 1).mod(SPEAKER_COLORS.size)])

/** Hebrew original, smaller, right to left (E05-REQ-02). */
@Composable
private fun HebrewText(text: String, color: Color) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Text(text, fontSize = HEBREW_TEXT_SIZE, color = color, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
    }
}

/** A line about the translation model: loading takes a while after the app starts, and a failure must be visible. */
data class ModelNote(val text: String, val error: Boolean)

@Composable
fun nllbNote(state: com.ozen.app.translate.nllb.NllbState): ModelNote? = when (state) {
    com.ozen.app.translate.nllb.NllbState.Loading -> ModelNote(stringResource(R.string.nllb_loading), false)
    is com.ozen.app.translate.nllb.NllbState.Failed -> ModelNote(stringResource(R.string.nllb_failed, state.reason), true)
    else -> null
}

@Composable
fun inputName(input: ActiveInput): String = when (input.kind) {
    InputKind.BUILTIN -> stringResource(R.string.input_builtin)
    InputKind.WIRED -> stringResource(R.string.input_wired)
    InputKind.USB -> stringResource(R.string.input_usb)
    InputKind.BLUETOOTH -> stringResource(R.string.input_bluetooth, input.name)
    InputKind.OTHER -> input.name.ifBlank { stringResource(R.string.output_other) }
}

@Composable
fun outputName(device: OutputDevice): String = when (device) {
    is OutputDevice.Bluetooth -> device.name
    OutputDevice.Speaker -> stringResource(R.string.output_speaker)
    OutputDevice.Wired -> stringResource(R.string.output_wired)
    OutputDevice.Other -> stringResource(R.string.output_other)
}
