package com.prod.contentnews.referral

/**
 * Parses EyeNewz share / App Link URIs:
 * - https://eyenewz.com/a/{articleId}?ref=...
 * - https://www.eyenewz.com/a/{articleId}?ref=...
 * - https://tech.eyenewz.com/a/{articleId}?ref=...
 * - https://tech.eyenewz.com/story/{articleId}?ref=...
 * - eyenewz://a/{articleId}?ref=...
 * - eyenewz://article/{articleId}?ref=...
 */
data class ShareDeepLink(
    val articleId: String?,
    val referrerUserId: String?,
)

fun parseShareDeepLink(uriString: String?): ShareDeepLink? {
    val raw = uriString?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return runCatching {
        val uri = java.net.URI(raw)
        val host = (uri.host ?: "").lowercase()
        val scheme = (uri.scheme ?: "").lowercase()
        val path = (uri.path ?: "").trim('/')
        val segments = path.split('/').filter { it.isNotBlank() }

        val isHttpHost = host == "eyenewz.com" || host == "www.eyenewz.com" || host == "tech.eyenewz.com"
        val isAppScheme = scheme == "eyenewz"
        if (!isHttpHost && !isAppScheme) return null

        val articleId = when {
            segments.size >= 2 && segments[0].equals("a", ignoreCase = true) ->
                segments[1].trim().takeIf { it.isNotEmpty() && !it.equals("home", ignoreCase = true) }
            segments.size >= 2 && segments[0].equals("story", ignoreCase = true) ->
                segments[1].trim().takeIf { it.isNotEmpty() && !it.equals("home", ignoreCase = true) }
            segments.size >= 2 && segments[0].equals("article", ignoreCase = true) ->
                segments[1].trim().takeIf { it.isNotEmpty() }
            segments.size == 1 && isAppScheme && segments[0] != "home" ->
                segments[0].trim().takeIf { it.isNotEmpty() }
            else -> null
        }

        val query = uri.rawQuery.orEmpty()
        val ref = query.split('&')
            .mapNotNull { part ->
                val idx = part.indexOf('=')
                if (idx <= 0) return@mapNotNull null
                val key = part.substring(0, idx)
                val value = part.substring(idx + 1)
                if (key.equals("ref", ignoreCase = true)) {
                    java.net.URLDecoder.decode(value, Charsets.UTF_8.name()).trim()
                        .takeIf { it.isNotEmpty() }
                } else {
                    null
                }
            }
            .firstOrNull()

        if (articleId.isNullOrBlank() && ref.isNullOrBlank()) return null
        ShareDeepLink(articleId = articleId, referrerUserId = ref)
    }.getOrNull()
}
