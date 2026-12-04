package com.ozen.app.setup

import com.ozen.app.asr.RecognizerEngine
import com.ozen.app.translate.TranslatorEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

enum class PackState { MISSING, DOWNLOADING, READY, FAILED }

data class ModelPackItem(
    val id: String,
    val label: String,
    val state: PackState,
    val detail: String = "",
    val engines: Set<RecognizerEngine> = RecognizerEngine.entries.toSet(),
    val translators: Set<TranslatorEngine> = TranslatorEngine.entries.toSet(),
)

data class CheckResult(val state: PackState, val detail: String = "")

/** One dependency of the Model pack. Only Prepare (download) may touch the network (AD-11). */
interface PackSource {
    val id: String
    val label: String
    val engines: Set<RecognizerEngine> get() = RecognizerEngine.entries.toSet()
    val translators: Set<TranslatorEngine> get() = TranslatorEngine.entries.toSet()
    suspend fun check(): CheckResult
    suspend fun download(): CheckResult
}

/** The single registry of Model pack items (AD-9). */
class Readiness(private val sources: List<PackSource>) {
    private val _items = MutableStateFlow(sources.map {
        ModelPackItem(it.id, it.label, PackState.MISSING, "", it.engines, it.translators)
    })
    val items: StateFlow<List<ModelPackItem>> = _items.asStateFlow()

    private val lock = Mutex()

    /** Re-checks every item; items being downloaded are left alone. */
    suspend fun refresh() {
        for (source in sources) {
            if (stateOf(source.id) == PackState.DOWNLOADING) continue
            set(source, runCatchingCheck { source.check() })
        }
    }

    /** Downloads every item of [engine] and [translator] that is not ready yet. Also serves as Retry. */
    suspend fun prepare(engine: RecognizerEngine, translator: TranslatorEngine = TranslatorEngine.MLKIT) {
        if (!lock.tryLock()) return // one Prepare at a time
        try {
            refresh()
            for (source in sources.filter { engine in it.engines && translator in it.translators }) {
                if (stateOf(source.id) == PackState.READY) continue
                set(source, CheckResult(PackState.DOWNLOADING))
                try {
                    // The download result is the truth; re-checking would hide a failure reason.
                    set(source, runCatchingCheck { source.download() })
                } catch (e: kotlinx.coroutines.CancellationException) {
                    set(source, CheckResult(PackState.MISSING)) // never stay "downloading" after a cancel
                    throw e
                }
            }
        } finally {
            lock.unlock()
        }
    }

    /** Start is enabled only when every item of the active engines is ready (E01-REQ-08). */
    fun isReady(engine: RecognizerEngine, translator: TranslatorEngine = TranslatorEngine.MLKIT): Boolean =
        _items.value.filter { engine in it.engines && translator in it.translators }.all { it.state == PackState.READY }

    private fun stateOf(id: String) = _items.value.first { it.id == id }.state

    private fun set(source: PackSource, result: CheckResult) = _items.update { list ->
        list.map { if (it.id == source.id) it.copy(state = result.state, detail = result.detail) else it }
    }

    private suspend fun runCatchingCheck(block: suspend () -> CheckResult): CheckResult = try {
        block()
    } catch (e: kotlinx.coroutines.CancellationException) {
        throw e
    } catch (e: Exception) {
        CheckResult(PackState.FAILED, e.message.orEmpty())
    }
}
