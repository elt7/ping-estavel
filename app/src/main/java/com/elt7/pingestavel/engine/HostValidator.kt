package com.elt7.pingestavel.engine

/**
 * Strict host/IP validation. Accepts IPv4, IPv6 and DNS hostnames only.
 * Rejects whitespace, shell metacharacters and any other injection payload.
 * Parsing is local — no DNS lookup is performed.
 */
object HostValidator {
    private const val MAX_HOST_LENGTH = 253
    private val IPV4 = Regex(
        """^(?:(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)\.){3}(?:25[0-5]|2[0-4]\d|1\d\d|[1-9]?\d)$""",
    )
    private val HOSTNAME_LABEL = Regex("""^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$""")
    private val ALLOWED_CHARS = Regex("""^[A-Za-z0-9.:\-\[\]]+$""")
    private val IPV6_HEXTET = Regex("""^[0-9A-Fa-f]{1,4}$""")

    fun normalize(raw: String?): String? {
        if (raw == null) return null
        var host = raw.trim()
        if (host.startsWith("[") && host.endsWith("]") && host.length > 2) {
            host = host.substring(1, host.length - 1)
        }
        return host.ifEmpty { null }
    }

    fun isValid(raw: String?): Boolean {
        val host = normalize(raw) ?: return false
        if (host.length > MAX_HOST_LENGTH) return false
        if (host.any { it.isWhitespace() }) return false
        if (!ALLOWED_CHARS.matches(host)) return false
        return isIpv4(host) || isIpv6(host) || isHostname(host)
    }

    fun isIpv4(host: String): Boolean = IPV4.matches(host)

    fun isIpv6(host: String): Boolean {
        if (!host.contains(':')) return false
        if (host.contains('.')) {
            val lastColon = host.lastIndexOf(':')
            if (lastColon < 0) return false
            val tail = host.substring(lastColon + 1)
            if (!isIpv4(tail)) return false
            val head = host.substring(0, lastColon + 1) + "0:0"
            return isIpv6(head)
        }
        if (host.contains(":::")) return false
        val compressCount = host.split("::").size - 1
        if (compressCount > 1) return false
        val parts = if (compressCount == 1) {
            val sides = host.split("::", limit = 2)
            val left = if (sides[0].isEmpty()) emptyList() else sides[0].split(':')
            val right = if (sides[1].isEmpty()) emptyList() else sides[1].split(':')
            if (left.any { it.isEmpty() } || right.any { it.isEmpty() }) return false
            if (left.size + right.size >= 8) return false
            left + right
        } else {
            val groups = host.split(':')
            if (groups.size != 8) return false
            if (groups.any { it.isEmpty() }) return false
            groups
        }
        return parts.all { IPV6_HEXTET.matches(it) }
    }

    fun isHostname(host: String): Boolean {
        if (host.startsWith('.') || host.endsWith('.') || host.contains("..")) return false
        if (host.contains(':')) return false
        val labels = host.split('.')
        if (labels.isEmpty() || labels.size > 127) return false
        if (labels.any { it.length > 63 || !HOSTNAME_LABEL.matches(it) }) return false
        return host.any { it.isLetter() }
    }
}
