package com.elt7.pingestavel.engine

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkScopeGateTest {

    @Test
    fun mobileOnlyPausesOnWifiAndAllowsCellular() {
        assertFalse(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_ONLY, NetworkKind.WIFI))
        assertTrue(NetworkScopeGate.isPausedOnWifi(ProbeScope.MOBILE_ONLY, NetworkKind.WIFI))
        assertTrue(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_ONLY, NetworkKind.CELLULAR))
        assertFalse(NetworkScopeGate.isPausedOnWifi(ProbeScope.MOBILE_ONLY, NetworkKind.CELLULAR))
    }

    @Test
    fun bothNetworksAllowWifiAndCellular() {
        assertTrue(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_AND_WIFI, NetworkKind.WIFI))
        assertTrue(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_AND_WIFI, NetworkKind.CELLULAR))
        assertFalse(NetworkScopeGate.isPausedOnWifi(ProbeScope.MOBILE_AND_WIFI, NetworkKind.WIFI))
    }

    @Test
    fun noNetworkNeverProbes() {
        assertFalse(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_ONLY, NetworkKind.NONE))
        assertFalse(NetworkScopeGate.shouldProbe(ProbeScope.MOBILE_AND_WIFI, NetworkKind.NONE))
    }

    @Test
    fun parseScopeDefaultsToMobileAndWifi() {
        assertTrue(NetworkScopeGate.parseScope(null) == ProbeScope.MOBILE_AND_WIFI)
        assertTrue(NetworkScopeGate.parseScope("MOBILE_ONLY") == ProbeScope.MOBILE_ONLY)
        assertTrue(NetworkScopeGate.parseScope("MOBILE_AND_WIFI") == ProbeScope.MOBILE_AND_WIFI)
    }
}
