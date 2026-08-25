package com.prod.contentnews.feature.feedback

import kotlinx.serialization.Serializable

enum class FeedbackType(val label: String) {
    Bug("Bug"),
    ContentIssue("Content issue"),
    Idea("Idea"),
    Other("Other"),
}

@Serializable
data class FeedbackItem(
    val id: String,
    val type: String,
    val body: String,
    val attachmentUri: String? = null,
    val createdAtEpochMs: Long,
    /** Always `local` until a backend sync lands. */
    val status: String = "local",
)
