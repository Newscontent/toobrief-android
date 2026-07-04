package com.prod.contentnews.util

/** iOS stub — UIActivityViewController requires SwiftUI/UIKit bridging; open URL as fallback. */
actual fun shareArticle(url: String, title: String) {
    // iOS share is handled natively in Swift; this stub satisfies the KMM expect contract.
    // The iOS host app is expected to override sharing via the Swift layer.
}
