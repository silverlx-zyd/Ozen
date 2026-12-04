package com.ozen.app.setup

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ozen.app.asr.RecognizerEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("ozen_settings")

const val MIN_RATE = 0.5f
const val MAX_RATE = 1.5f
const val DEFAULT_RATE = 1.0f

class Settings(private val context: Context) {
    private val rateKey = floatPreferencesKey("speech_rate")
    private val engineKey = stringPreferencesKey("recognizer_engine")

    val speechRate: Flow<Float> = context.store.data.map { it[rateKey] ?: DEFAULT_RATE }
    val engine: Flow<RecognizerEngine> = context.store.data.map { prefs -> engineOf(prefs) }

    suspend fun setSpeechRate(rate: Float) =
        context.store.edit { it[rateKey] = rate.coerceIn(MIN_RATE, MAX_RATE) }

    suspend fun setEngine(engine: RecognizerEngine) = context.store.edit { it[engineKey] = engine.name }

    private fun engineOf(prefs: Preferences) =
        prefs[engineKey]?.let { runCatching { RecognizerEngine.valueOf(it) }.getOrNull() } ?: RecognizerEngine.SYSTEM
}
