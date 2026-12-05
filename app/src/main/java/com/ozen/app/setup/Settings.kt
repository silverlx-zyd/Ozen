package com.ozen.app.setup

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.translate.TranslatorEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("ozen_settings")

const val MIN_RATE = 0.5f
const val MAX_RATE = 1.5f
const val DEFAULT_RATE = 1.0f

/** Silence after speech that closes a phrase. Shorter = faster translation, but long sentences get cut. */
const val MIN_SILENCE = 0.4f
const val MAX_SILENCE = 1.6f
const val DEFAULT_SILENCE = 0.8f

fun clampSilence(seconds: Float) = seconds.coerceIn(MIN_SILENCE, MAX_SILENCE)

class Settings(private val context: Context) {
    private val rateKey = floatPreferencesKey("speech_rate")
    private val manualKey = booleanPreferencesKey("engine_manual")
    private val engineKey = stringPreferencesKey("recognizer_engine")

    private val listenWhileSpeakingKey = booleanPreferencesKey("listen_while_speaking")

    /** Keep the microphone open while the Russian plays on the phone speaker (own engine only). */
    val listenWhileSpeaking: Flow<Boolean> = context.store.data.map { it[listenWhileSpeakingKey] ?: true }

    suspend fun setListenWhileSpeaking(on: Boolean) = context.store.edit { it[listenWhileSpeakingKey] = on }

    private val silenceKey = floatPreferencesKey("silence_sec")

    val silence: Flow<Float> = context.store.data.map { clampSilence(it[silenceKey] ?: DEFAULT_SILENCE) }

    suspend fun setSilence(seconds: Float) = context.store.edit { it[silenceKey] = clampSilence(seconds) }

    private val translatorKey = stringPreferencesKey("translator_engine")

    val translator: Flow<TranslatorEngine> = context.store.data.map { prefs ->
        prefs[translatorKey]?.let { runCatching { TranslatorEngine.valueOf(it) }.getOrNull() } ?: TranslatorEngine.MLKIT
    }

    suspend fun setTranslator(engine: TranslatorEngine) = context.store.edit { it[translatorKey] = engine.name }

    val speechRate: Flow<Float> = context.store.data.map { it[rateKey] ?: DEFAULT_RATE }
    val engine: Flow<RecognizerEngine> = context.store.data.map { prefs -> engineOf(prefs) }

    suspend fun setSpeechRate(rate: Float) =
        context.store.edit { it[rateKey] = rate.coerceIn(MIN_RATE, MAX_RATE) }

    val engineChosenManually: Flow<Boolean> = context.store.data.map { it[manualKey] ?: false }

    suspend fun setEngine(engine: RecognizerEngine, manual: Boolean) = context.store.edit {
        it[engineKey] = engine.name
        it[manualKey] = manual
    }

    private fun engineOf(prefs: Preferences) =
        prefs[engineKey]?.let { runCatching { RecognizerEngine.valueOf(it) }.getOrNull() } ?: RecognizerEngine.SYSTEM
}
