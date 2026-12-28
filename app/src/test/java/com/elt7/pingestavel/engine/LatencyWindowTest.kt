package com.elt7.pingestavel.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LatencyWindowTest {

    @Test
    fun emptyWindowHasNoStats() {
        val snapshot = LatencyWindow().snapshot()
        assertNull(snapshot.currentMs)
        assertNull(snapshot.averageMs)
        assertNull(snapshot.minMs)
        assertNull(snapshot.maxMs)
        assertNull(snapshot.jitterMs)
        assertEquals(0.0, snapshot.lossPercent, 0.0)
        assertEquals(0, snapshot.sampleCount)
    }

    @Test
    fun computesAverageMinMaxAndCurrent() {
        val window = LatencyWindow()
        window.addSuccess(20)
        window.addSuccess(40)
        window.addSuccess(30)
        val snapshot = window.snapshot()
        assertEquals(30, snapshot.currentMs)
        assertEquals(30.0, snapshot.averageMs!!, 0.001)
        assertEquals(20, snapshot.minMs)
        assertEquals(40, snapshot.maxMs)
        assertEquals(3, snapshot.successCount)
    }

    @Test
    fun jitterIsMeanAbsoluteConsecutiveDifference() {
        val window = LatencyWindow()
        window.addSuccess(20)
        window.addSuccess(30)
        window.addSuccess(25)
        // |30-20| + |25-30| = 15; 15 / 2 = 7.5
        assertEquals(7.5, window.snapshot().jitterMs!!, 0.001)
    }

    @Test
    fun packetLossUsesFailedOverTotal() {
        val window = LatencyWindow()
        window.addSuccess(20)
        window.addFailure()
        window.addSuccess(22)
        window.addFailure()
        val snapshot = window.snapshot()
        assertEquals(50.0, snapshot.lossPercent, 0.001)
        assertEquals(4, snapshot.sampleCount)
        assertEquals(2, snapshot.successCount)
        assertEquals(22, snapshot.currentMs)
    }

    @Test
    fun rollingWindowDropsOldestSample() {
        val window = LatencyWindow(capacity = 3)
        window.addSuccess(10)
        window.addSuccess(20)
        window.addSuccess(30)
        window.addSuccess(40)
        val snapshot = window.snapshot()
        assertEquals(listOf(20, 30, 40), snapshot.history)
        assertEquals(30.0, snapshot.averageMs!!, 0.001)
        assertEquals(20, snapshot.minMs)
        assertEquals(40, snapshot.maxMs)
    }

    @Test
    fun jitterIgnoresLostSamplesWhenComputingSuccessSeries() {
        val window = LatencyWindow()
        window.addSuccess(10)
        window.addFailure()
        window.addSuccess(16)
        // successes 10 then 16 -> jitter 6
        assertEquals(6.0, window.snapshot().jitterMs!!, 0.001)
        assertTrue(window.snapshot().lossPercent > 0.0)
    }
}
