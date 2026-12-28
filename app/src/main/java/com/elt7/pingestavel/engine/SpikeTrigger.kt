package com.elt7.pingestavel.engine

/**
 * When a successful probe exceeds the configured latency threshold,
 * an immediate lightweight keep-alive follow-up should be sent.
 * A null or non-positive threshold means the feature is disabled.
 */
object SpikeTrigger {
    fun shouldFollowUp(rttMs: Int?, thresholdMs: Int?): Boolean {
        if (rttMs == null) return false
        if (thresholdMs == null || thresholdMs <= 0) return false
        return rttMs > thresholdMs
    }

    fun parseThresholdMs(raw: String?): Int? {
        if (raw.isNullOrBlank()) return DEFAULT_THRESHOLD_MS
        if (raw == DISABLED) return null
        val value = raw.toIntOrNull() ?: return DEFAULT_THRESHOLD_MS
        return if (value <= 0) null else value
    }

    const val DISABLED = "off"
    const val DEFAULT_THRESHOLD_MS = 300
    val OPTIONS_MS: List<Int?> = listOf(null, 150, 300, 500, 1000)
}
