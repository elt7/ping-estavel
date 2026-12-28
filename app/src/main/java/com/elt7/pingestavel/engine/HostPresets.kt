package com.elt7.pingestavel.engine

object HostPresets {
    const val CLOUDFLARE = "1.1.1.1"
    const val GOOGLE = "8.8.8.8"
    const val QUAD9 = "9.9.9.9"
    const val DEFAULT = CLOUDFLARE
    val ALL = listOf(CLOUDFLARE, GOOGLE, QUAD9)

    fun isPreset(host: String): Boolean = ALL.contains(host)
}
