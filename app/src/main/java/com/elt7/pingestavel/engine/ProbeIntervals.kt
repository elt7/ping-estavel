package com.elt7.pingestavel.engine

object ProbeIntervals {
    val OPTIONS_MS = longArrayOf(1_000L, 2_000L, 3_000L, 5_000L, 10_000L, 15_000L)
    const val DEFAULT_MS = 3_000L

    fun sanitize(intervalMs: Long): Long {
        return if (OPTIONS_MS.contains(intervalMs)) intervalMs else DEFAULT_MS
    }
}
