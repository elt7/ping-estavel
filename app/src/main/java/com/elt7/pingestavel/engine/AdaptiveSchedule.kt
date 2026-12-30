package com.elt7.pingestavel.engine

/** One instance per service session, confined to its worker thread. */
internal class AdaptiveSchedule {
    data class Plan(val probe: Boolean, val delayMs: Long, val allowFollowUp: Boolean = false)

    private var previous: ServicePhase? = null
    private var previousInterval = 0L
    private var offlineDelay = 0L

    /** Null keeps the pending timer intact, including during duplicate Android callbacks. */
    fun update(
        phase: ServicePhase,
        intervalMs: Long,
        interactive: Boolean,
        powerSave: Boolean,
        timer: Boolean = false,
        force: Boolean = false,
    ): Plan? {
        val base = ProbeIntervals.sanitize(intervalMs)
        val interval = when {
            phase != ServicePhase.RUNNING -> 0L
            powerSave -> 60_000L
            !interactive -> 30_000L
            else -> base
        }
        val transition = previous != phase
        val faster = interval < previousInterval
        if (!timer && !force && !transition && interval == previousInterval) return null
        previous = phase
        previousInterval = interval

        if (phase == ServicePhase.NO_NETWORK) {
            // Only recheck the local network state. A network callback bypasses this delay.
            if (transition || timer) {
                offlineDelay = if (transition) 30_000L else (offlineDelay * 2).coerceAtMost(300_000L)
            }
            return Plan(false, offlineDelay)
        }
        offlineDelay = 0L
        if (phase == ServicePhase.PAUSED_WIFI) return Plan(false, 300_000L)
        if (phase == ServicePhase.STOPPED) return null
        return Plan(
            probe = transition || faster || force || timer,
            delayMs = interval,
            allowFollowUp = interactive && !powerSave,
        )
    }
}
