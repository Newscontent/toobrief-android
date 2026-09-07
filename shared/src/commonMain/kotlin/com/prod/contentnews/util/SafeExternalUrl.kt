package com.prod.contentnews.util

import io.ktor.http.Url

/**
 * Validates untrusted URLs from feeds, push payloads, and deep links before opening
 * or downloading in the client.
 */
object SafeExternalUrl {
    private val blockedSchemes = setOf(
        "javascript",
        "intent",
        "file",
        "data",
        "vbscript",
    )

    fun isSafeHttpUrl(url: String, allowHttp: Boolean = false): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        return runCatching {
            val parsed = Url(trimmed)
            val scheme = parsed.protocol.name.lowercase()
            if (scheme in blockedSchemes) return false
            when (scheme) {
                "https" -> !isBlockedHost(parsed.host)
                "http" -> allowHttp && !isBlockedHost(parsed.host)
                else -> false
            }
        }.getOrDefault(false)
    }

    fun isSafeMailto(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()
        return lower.startsWith("mailto:") &&
            !trimmed.contains('\n') &&
            !trimmed.contains('\r') &&
            !lower.contains("javascript:")
    }

    fun isSafeBrowsableUrl(url: String, allowHttp: Boolean = false): Boolean =
        isSafeHttpUrl(url, allowHttp) || isSafeMailto(url)

    fun isSafeMediaUrl(url: String, allowHttp: Boolean = false): Boolean =
        isSafeHttpUrl(url, allowHttp)

    fun sanitizeBrowsable(url: String, allowHttp: Boolean = false): String? =
        url.trim().takeIf { isSafeBrowsableUrl(it, allowHttp) }

    fun sanitizeMedia(url: String, allowHttp: Boolean = false): String? =
        url.trim().takeIf { isSafeMediaUrl(it, allowHttp) }

    fun isAllowedYouTubeEmbedNavigation(url: String): Boolean {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("about:blank", ignoreCase = true)) return true
        return runCatching {
            val host = Url(trimmed).host.lowercase()
            host == "toobrief.com" ||
                host.endsWith(".toobrief.com") ||
                host == "youtube.com" ||
                host.endsWith(".youtube.com") ||
                host == "youtube-nocookie.com" ||
                host.endsWith(".youtube-nocookie.com") ||
                host == "googlevideo.com" ||
                host.endsWith(".googlevideo.com") ||
                host == "gstatic.com" ||
                host.endsWith(".gstatic.com") ||
                host == "ytimg.com" ||
                host.endsWith(".ytimg.com")
        }.getOrDefault(false)
    }

    private fun isBlockedHost(host: String): Boolean {
        val normalized = host.lowercase().trim().removePrefix("[").removeSuffix("]")
        if (normalized.isBlank()) return true
        if (normalized == "localhost" || normalized.endsWith(".localhost")) return true
        if (normalized == "::1") return true

        val ipv4 = normalized.split('.').mapNotNull { it.toIntOrNull() }
        if (ipv4.size == 4) {
            return when {
                ipv4[0] == 10 -> true
                ipv4[0] == 127 -> true
                ipv4[0] == 169 && ipv4[1] == 254 -> true
                ipv4[0] == 172 && ipv4[1] in 16..31 -> true
                ipv4[0] == 192 && ipv4[1] == 168 -> true
                ipv4[0] == 0 -> true
                else -> false
            }
        }

        return normalized.startsWith("fe80:") ||
            normalized.startsWith("fc") ||
            normalized.startsWith("fd")
    }
}
