package com.elt7.pingestavel.engine

enum class NetworkKind {
    NONE,
    WIFI,
    CELLULAR,
    OTHER,
}

enum class ProbeScope {
    MOBILE_ONLY,
    MOBILE_AND_WIFI,
}

/**
 * Decides whether probing is allowed for the current transport and user scope.
 * Mobile-only mode pauses on Wi-Fi and resumes automatically on cellular.
 */
object NetworkScopeGate {
    fun shouldProbe(scope: ProbeScope, kind: NetworkKind): Boolean {
        return when (kind) {
            NetworkKind.NONE -> false
            NetworkKind.CELLULAR -> true
            NetworkKind.WIFI -> scope == ProbeScope.MOBILE_AND_WIFI
            NetworkKind.OTHER -> scope == ProbeScope.MOBILE_AND_WIFI
        }
    }

    fun isPausedOnWifi(scope: ProbeScope, kind: NetworkKind): Boolean {
        return scope == ProbeScope.MOBILE_ONLY && kind == NetworkKind.WIFI
    }

    fun parseScope(raw: String?): ProbeScope {
        return if (raw == ProbeScope.MOBILE_ONLY.name) {
            ProbeScope.MOBILE_ONLY
        } else {
            ProbeScope.MOBILE_AND_WIFI
        }
    }
}
