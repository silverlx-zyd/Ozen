package com.ozen.app.setup

import com.ozen.app.asr.RecognizerEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class PackState { MISSING, DOWNLOADING, READY, FAILED }

data class ModelPackItem(
    val id: String,
    val label: String,
    val state: PackState,
    val detail: String = "",
    val engines: Set<RecognizerEngine> = RecognizerEngine.entries.toSet(),
)

data class CheckResult(val state: PackState, val detail: String = "")

/** One dependency of the Model pack. Only Prepare (download) may touch the network (AD-11). */
interface PackSource {
    val id: String
    val label: String
    val engines: Set<RecognizerEngine> get() = RecognizerEngine.entries.toSet()
    suspend fun check(): CheckResult
    suspend fun download(): CheckResult
}

/** The single registry of Model pack items (AD-9). */
class Readiness(private val sources: List<PackSource>) {
    private val _items = MutableStateFlow(sources.map {
        ModelPackItem(it.id, it.label, PackState.MISSING, "", it.engines)
    })
    val items: StateFlow<List<ModelPackItem>> = _items.asStateFlow()

    suspend fun refresh() {
        for (source in sources) set(source, runCatchingCheck { source.check() })
    }

    /** Downloads every item of [engine] that is not ready yet. Also serves as Retry. */
    suspend fun prepare(engine: RecognizerEngine) {
        refresh()
        for (source in sources.filter { engine in it.engines }) {
            if (stateOf(source.id) == PackState.READY) continue
            set(source, CheckResult(PackState.DOWNLOADING))
            set(source, runCatchingCheck { source.download() })
        }
        refresh()
    }

    /** Start is enabled only when every item of the active engine is ready (E01-REQ-08). */
    fun isReady(engine: RecognizerEngine): Boolean =
        _items.value.filter { engine in it.engines }.all { it.state == PackState.READY }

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
