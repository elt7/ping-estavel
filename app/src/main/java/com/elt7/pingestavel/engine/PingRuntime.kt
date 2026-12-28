package com.elt7.pingestavel.engine

import java.util.concurrent.CopyOnWriteArrayList

enum class ServicePhase {
    STOPPED,
    RUNNING,
    PAUSED_WIFI,
    NO_NETWORK,
}

data class PingUiState(
    val phase: ServicePhase = ServicePhase.STOPPED,
    val networkKind: NetworkKind = NetworkKind.NONE,
    val networkLabelKey: String = "none",
    val host: String = HostPresets.DEFAULT,
    val snapshot: LatencySnapshot = LatencyWindow().snapshot(),
)

/**
 * In-process state shared by the foreground service, activity and QS tile.
 */
object PingRuntime {
    @Volatile
    var state: PingUiState = PingUiState()
        private set

    private val listeners = CopyOnWriteArrayList<(PingUiState) -> Unit>()

    fun addListener(listener: (PingUiState) -> Unit) {
        listeners.add(listener)
        listener(state)
    }

    fun removeListener(listener: (PingUiState) -> Unit) {
        listeners.remove(listener)
    }

    @Synchronized
    fun publish(next: PingUiState) {
        state = next
        listeners.forEach { it(next) }
    }

    fun isActive(): Boolean = state.phase != ServicePhase.STOPPED
}
