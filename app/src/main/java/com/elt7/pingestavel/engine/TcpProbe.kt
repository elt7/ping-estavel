package com.elt7.pingestavel.engine

import java.net.InetSocketAddress
import java.net.Socket

/**
 * Non-root TCP connect RTT. Opens a socket, measures handshake time and closes
 * immediately. Tries 443 first, then 53. Works on carriers that block ICMP.
 */
object TcpProbe {
    const val DEFAULT_TIMEOUT_MS = 2_000
    val PORTS = intArrayOf(443, 53)

    fun measureRttMs(
        host: String,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS,
        ports: IntArray = PORTS,
    ): Int? {
        if (!HostValidator.isValid(host)) return null
        val normalized = HostValidator.normalize(host) ?: return null
        for (port in ports) {
            val rtt = connectOnce(normalized, port, timeoutMs)
            if (rtt != null) return rtt
        }
        return null
    }

    internal fun connectOnce(host: String, port: Int, timeoutMs: Int): Int? {
        val started = System.nanoTime()
        return try {
            Socket().use { socket ->
                socket.tcpNoDelay = true
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            val elapsedMs = ((System.nanoTime() - started) / 1_000_000L).toInt()
            elapsedMs.coerceAtLeast(1)
        } catch (_: Exception) {
            null
        }
    }
}
