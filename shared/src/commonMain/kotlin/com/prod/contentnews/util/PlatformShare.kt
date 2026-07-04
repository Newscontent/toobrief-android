package com.prod.contentnews.util

/**
 * Platform-specific share sheet implementation.
 * Android: triggers the native Intent.ACTION_SEND chooser.
 * iOS: uses UIActivityViewController (stub for now).
 */
expect fun shareArticle(url: String, title: String)
