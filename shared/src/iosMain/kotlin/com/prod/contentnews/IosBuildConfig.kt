package com.prod.contentnews

import platform.Foundation.NSBundle

object IosBuildConfig {
    val NEWS_API_BASE_URL: String
        get() = bundleString("NEWS_API_BASE_URL") ?: IosGradleSecrets.NEWS_API_BASE_URL

    val NEWS_API_KEY: String
        get() = bundleString("NEWS_API_KEY") ?: IosGradleSecrets.NEWS_API_KEY

    val USE_FAKE_NEWS: Boolean
        get() = bundleString("USE_FAKE_NEWS")?.equals("true", ignoreCase = true)
            ?: IosGradleSecrets.USE_FAKE_NEWS

    private fun bundleString(key: String): String? {
        val raw = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String ?: return null
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("$(") && trimmed.endsWith(")")) return null
        return trimmed
    }
}
