package com.elt7.pingestavel.engine

data class LatencySnapshot(
    val currentMs: Int?,
    val averageMs: Double?,
    val minMs: Int?,
    val maxMs: Int?,
    val jitterMs: Double?,
    val lossPercent: Double,
    val history: List<Int?>,
    val sampleCount: Int,
    val successCount: Int,
)

/**
 * Rolling window of probe results. A null sample is a lost probe.
 * Jitter is the mean absolute difference between consecutive successful RTTs.
 */
class LatencyWindow(private val capacity: Int = DEFAULT_CAPACITY) {
    private val samples = ArrayDeque<Int?>(capacity)

    fun addSuccess(rttMs: Int) {
        add(rttMs.coerceAtLeast(0))
    }

    fun addFailure() {
        add(null)
    }

    fun reset() {
        samples.clear()
    }

    fun snapshot(): LatencySnapshot {
        val history = samples.toList()
        val successes = history.filterNotNull()
        val current = history.lastOrNull { it != null } ?: history.lastOrNull()
        val average = if (successes.isEmpty()) null else successes.average()
        val min = successes.minOrNull()
        val max = successes.maxOrNull()
        val jitter = jitterOf(successes)
        val loss = if (history.isEmpty()) {
            0.0
        } else {
            (history.count { it == null }.toDouble() / history.size.toDouble()) * 100.0
        }
        return LatencySnapshot(
            currentMs = current,
            averageMs = average,
            minMs = min,
            maxMs = max,
            jitterMs = jitter,
            lossPercent = loss,
            history = history,
            sampleCount = history.size,
            successCount = successes.size,
        )
    }

    private fun add(sample: Int?) {
        if (samples.size >= capacity) {
            samples.removeFirst()
        }
        samples.addLast(sample)
    }

    companion object {
        const val DEFAULT_CAPACITY = 30

        fun jitterOf(successes: List<Int>): Double? {
            if (successes.size < 2) return if (successes.isEmpty()) null else 0.0
            var total = 0.0
            for (i in 1 until successes.size) {
                total += kotlin.math.abs(successes[i] - successes[i - 1])
            }
            return total / (successes.size - 1)
        }
    }
}
