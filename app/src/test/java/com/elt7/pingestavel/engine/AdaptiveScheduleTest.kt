package com.elt7.pingestavel.engine

import com.elt7.pingestavel.engine.ServicePhase.NO_NETWORK
import com.elt7.pingestavel.engine.ServicePhase.PAUSED_WIFI
import com.elt7.pingestavel.engine.ServicePhase.RUNNING
import com.elt7.pingestavel.engine.ServicePhase.STOPPED
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveScheduleTest {
    private val schedule = AdaptiveSchedule()

    private fun update(
        phase: ServicePhase = RUNNING,
        screen: Boolean = true,
        saver: Boolean = false,
        tick: Boolean = false,
        interval: Long = 3_000,
        force: Boolean = false,
    ) = schedule.update(phase, interval, screen, saver, tick, force)

    @Test fun respectsEveryConfiguredIntervalAndRejectsBadValues() {
        for (ms in ProbeIntervals.OPTIONS_MS) {
            val plan = update(tick = true, interval = ms)!!
            assertEquals(ms, plan.delayMs)
            assertTrue(plan.probe && plan.allowFollowUp)
        }
        assertEquals(ProbeIntervals.DEFAULT_MS, update(interval = -1)!!.delayMs)
    }

    @Test fun screenOffSlowsDownWithoutExtraProbeAndWakeResumesNow() {
        update()
        val off = update(screen = false)!!
        assertFalse(off.probe)
        assertEquals(30_000L, off.delayMs)
        val due = update(screen = false, tick = true)!!
        assertTrue(due.probe)
        assertFalse(due.allowFollowUp)
        val wake = update()!!
        assertTrue(wake.probe && wake.allowFollowUp)
        assertEquals(3_000L, wake.delayMs)
    }

    @Test fun saverTakesPrecedenceUntilDisabled() {
        update()
        val saver = update(saver = true)!!
        assertFalse(saver.probe || saver.allowFollowUp)
        assertEquals(60_000L, saver.delayMs)
        assertNull(update(screen = false, saver = true))
        assertNull(update(saver = true))
        assertTrue(update()!!.probe)
    }

    @Test fun offlineBackoffCapsAndNotificationsDoNotAdvanceIt() {
        update()
        assertEquals(30_000L, update(NO_NETWORK)!!.delayMs)
        for (delay in listOf(60L, 120L, 240L, 300L, 300L)) {
            assertNull(update(NO_NETWORK))
            assertNull(update(NO_NETWORK, screen = false, saver = true))
            val plan = update(NO_NETWORK, tick = true)!!
            assertFalse(plan.probe || plan.allowFollowUp)
            assertEquals(delay * 1000, plan.delayMs)
        }
        assertTrue(update()!!.probe)
        assertEquals(30_000L, update(NO_NETWORK)!!.delayMs)
    }

    @Test fun offlineStartupAndReconnectionWhileAsleep() {
        assertFalse(update(NO_NETWORK)!!.probe)
        val restored = update(screen = false)!!
        assertTrue(restored.probe)
        assertFalse(restored.allowFollowUp)
        assertEquals(30_000L, restored.delayMs)
    }

    @Test fun pausedWifiNeverProbesEvenOnWakeOrPreferenceChange() {
        assertFalse(update(PAUSED_WIFI, screen = false)!!.probe)
        assertNull(update(PAUSED_WIFI))
        assertFalse(update(PAUSED_WIFI, tick = true)!!.probe)
        assertFalse(update(PAUSED_WIFI, force = true)!!.probe)
        assertTrue(update()!!.probe)
    }

    @Test fun repeatedEventsKeepTimerAndStoppedSessionDoesNotProbe() {
        assertTrue(update()!!.probe)
        repeat(10) { assertNull(update()) }
        assertTrue(update(tick = true)!!.probe)
        assertNull(update(STOPPED))
        assertNull(update(STOPPED, tick = true))
    }

    @Test fun intervalChangedDuringSaverIsRestoredOnExit() {
        update(saver = true)
        assertNull(update(saver = true, interval = 15_000))
        val normal = update(interval = 15_000)!!
        assertTrue(normal.probe)
        assertEquals(15_000L, normal.delayMs)
    }
}
