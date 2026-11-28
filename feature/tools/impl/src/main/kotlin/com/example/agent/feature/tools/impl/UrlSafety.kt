package com.example.agent.feature.tools.impl

import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI

/**
 * URL policy for [fetch_url].
 *
 * Only public HTTPS endpoints on the default port are allowed. Hostnames are resolved and every
 * resolved address is checked, which blocks most DNS-based SSRF attempts. Redirects must be
 * validated the same way by the fetcher.
 */
internal object UrlSafety {
    const val MAX_URL_CHARS: Int = 2048

    private val ipv4Literal = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val driveLetter = Regex("""^[A-Za-z]:""")

    fun validate(raw: String): URI {
        if (raw.isBlank()) throw ToolArgumentException("Invalid URL: URL must not be blank")
        if (raw.length > MAX_URL_CHARS) {
            throw ToolArgumentException("Invalid URL: URL must be at most $MAX_URL_CHARS characters")
        }
        if (raw.any { it.isWhitespace() || it.code < 0x20 }) {
            throw ToolArgumentException("Invalid URL: URL must not contain whitespace or control characters")
        }
        val uri =
            try {
                URI(raw)
            } catch (_: Exception) {
                throw ToolArgumentException("Invalid URL: malformed URL")
            }
        if (!"https".equals(uri.scheme, ignoreCase = true)) {
            throw ToolArgumentException("Invalid URL: only https is allowed")
        }
        if (uri.rawUserInfo != null || uri.rawAuthority?.contains('@') == true) {
            throw ToolArgumentException("Invalid URL: userinfo is not allowed")
        }
        if (uri.port != -1 && uri.port != HTTPS_PORT) {
            throw ToolArgumentException("Invalid URL: only the default HTTPS port (443) is allowed")
        }
        if (driveLetter.containsMatchIn(uri.rawAuthority.orEmpty())) {
            throw ToolArgumentException("Invalid URL: malformed host")
        }
        val host = uri.host ?: throw ToolArgumentException("Invalid URL: URL must include a host")
        val normalizedHost = normalizeHost(host)
        if (normalizedHost.isEmpty()) throw ToolArgumentException("Invalid URL: URL must include a host")
        if (normalizedHost == "localhost" || normalizedHost.endsWith(".localhost")) {
            throw ToolArgumentException("Invalid URL: localhost is not allowed")
        }
        if (normalizedHost.contains('%')) {
            throw ToolArgumentException("Invalid URL: scoped IPv6 addresses are not allowed")
        }
        if (ipv4Literal.matches(normalizedHost)) {
            val address =
                try {
                    InetAddress.getByName(normalizedHost)
                } catch (_: Exception) {
                    throw ToolArgumentException("Invalid URL: malformed IPv4 address")
                }
            if (isBlocked(address)) {
                throw ToolArgumentException("Invalid URL: private, loopback or reserved addresses are not allowed")
            }
        }
        if (normalizedHost.contains(':')) {
            val address =
                try {
                    InetAddress.getByName(normalizedHost)
                } catch (_: Exception) {
                    throw ToolArgumentException("Invalid URL: malformed IPv6 address")
                }
            if (isBlocked(address)) {
                throw ToolArgumentException("Invalid URL: private, loopback or reserved addresses are not allowed")
            }
        }
        return uri
    }

    /** Resolves [uri]'s host and rejects the URL if any address is non-public. */
    fun resolvePublicAddresses(uri: URI): List<InetAddress> {
        val host = uri.host ?: throw ToolArgumentException("Invalid URL: URL must include a host")
        val addresses =
            try {
                InetAddress.getAllByName(normalizeHost(host)).toList()
            } catch (_: Exception) {
                throw ToolArgumentException("Invalid URL: host could not be resolved")
            }
        if (addresses.isEmpty()) {
            throw ToolArgumentException("Invalid URL: host could not be resolved")
        }
        if (addresses.any(::isBlocked)) {
            throw ToolArgumentException("Invalid URL: private, loopback or reserved addresses are not allowed")
        }
        return addresses
    }

    private fun normalizeHost(host: String): String =
        host
            .removePrefix("[")
            .removeSuffix("]")
            .trimEnd('.')
            .lowercase()

    private fun isBlocked(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress ||
            address.isLoopbackAddress ||
            address.isLinkLocalAddress ||
            address.isSiteLocalAddress ||
            address.isMulticastAddress
        ) {
            return true
        }
        return when (address) {
            is Inet4Address -> isBlockedIpv4(address.address)
            is Inet6Address -> isBlockedIpv6(address.address)
            else -> true
        }
    }

    private fun isBlockedIpv4(bytes: ByteArray): Boolean {
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF
        val third = bytes[2].toInt() and 0xFF
        return when {
            first == 0 -> true // "this" network
            first == 10 -> true
            first == 100 && second in 64..127 -> true // carrier-grade NAT
            first == 127 -> true
            first == 169 && second == 254 -> true
            first == 172 && second in 16..31 -> true
            first == 192 && second == 0 && third == 0 -> true
            first == 192 && second == 0 && third == 2 -> true // TEST-NET-1
            first == 192 && second == 168 -> true
            first == 198 && second in 18..19 -> true // benchmarking
            first == 198 && second == 51 && third == 100 -> true // TEST-NET-2
            first == 203 && second == 0 && third == 113 -> true // TEST-NET-3
            first >= 224 -> true // multicast and reserved
            else -> false
        }
    }

    private fun isBlockedIpv6(bytes: ByteArray): Boolean {
        if ((bytes[0].toInt() and 0xFE) == 0xFC) return true // unique local fc00::/7
        if (bytes.size == 16 &&
            bytes[0].toInt() == 0x20 &&
            bytes[1].toInt() == 0x01 &&
            bytes[2].toInt() == 0x0D &&
            bytes[3].toInt() == 0xB8
        ) {
            return true // documentation 2001:db8::/32
        }
        // IPv4-mapped address: ::ffff:a.b.c.d
        val mapped =
            bytes.size == 16 &&
                bytes.take(10).all { it.toInt() == 0 } &&
                bytes[10].toInt() == 0xFF &&
                bytes[11].toInt() == 0xFF
        if (mapped) return isBlockedIpv4(bytes.copyOfRange(12, 16))
        return false
    }

    private const val HTTPS_PORT = 443
}
