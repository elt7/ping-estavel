package com.elt7.pingestavel.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpikeTriggerTest {

    @Test
    fun disabledThresholdNeverFollowsUp() {
        assertFalse(SpikeTrigger.shouldFollowUp(900, null))
        assertFalse(SpikeTrigger.shouldFollowUp(900, 0))
        assertFalse(SpikeTrigger.shouldFollowUp(null, 300))
    }

    @Test
    fun followUpWhenRttExceedsThreshold() {
        assertTrue(SpikeTrigger.shouldFollowUp(301, 300))
        assertTrue(SpikeTrigger.shouldFollowUp(151, 150))
        assertTrue(SpikeTrigger.shouldFollowUp(1001, 1000))
    }

    @Test
    fun noFollowUpWhenRttIsAtOrBelowThreshold() {
        assertFalse(SpikeTrigger.shouldFollowUp(300, 300))
        assertFalse(SpikeTrigger.shouldFollowUp(150, 300))
        assertFalse(SpikeTrigger.shouldFollowUp(24, 300))
    }

    @Test
    fun parseThresholdHandlesDisabledAndDefaults() {
        assertNull(SpikeTrigger.parseThresholdMs("off"))
        assertNull(SpikeTrigger.parseThresholdMs("0"))
        assertEquals(300, SpikeTrigger.parseThresholdMs(null))
        assertEquals(150, SpikeTrigger.parseThresholdMs("150"))
        assertEquals(500, SpikeTrigger.parseThresholdMs("500"))
    }
}
