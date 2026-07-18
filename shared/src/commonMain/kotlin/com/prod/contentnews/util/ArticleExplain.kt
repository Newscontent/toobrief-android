package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

/**
 * Explain-mode payload: takeaways plus optional quiz when the API provided one.
 * Takeaways may be derived from summary/whyItMatters; quiz is never invented client-side.
 */
data class ExplainContent(
    val takeaways: List<String>,
    val quizPrompt: String?,
    val quizOptions: List<String>,
    val quizAnswerIndex: Int?,
) {
    val hasQuiz: Boolean
        get() = !quizPrompt.isNullOrBlank() &&
            quizOptions.size >= 2 &&
            quizAnswerIndex != null &&
            quizAnswerIndex in quizOptions.indices
}

fun Article.explainContent(): ExplainContent {
    val bullets = takeaways
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .take(3)
        .ifEmpty { deriveTakeaways() }

    val prompt = quizPrompt?.trim()?.takeIf { it.isNotBlank() }
    val options = quizOptions.map { it.trim() }.filter { it.isNotBlank() }.take(4)
    val answer = quizAnswerIndex
    val hasQuiz = !prompt.isNullOrBlank() &&
        options.size >= 2 &&
        answer != null &&
        answer in options.indices

    return ExplainContent(
        takeaways = bullets,
        quizPrompt = if (hasQuiz) prompt else null,
        quizOptions = if (hasQuiz) options else emptyList(),
        quizAnswerIndex = if (hasQuiz) answer else null,
    )
}

private fun Article.deriveTakeaways(): List<String> {
    val points = mutableListOf<String>()
    whyItMatters?.trim()?.takeIf { it.isNotBlank() }?.let { points.add(it) }
    summary
        .split(Regex("""(?<=[.!?])\s+"""))
        .map { it.trim() }
        .filter { it.length in 24..160 }
        .take(3 - points.size)
        .forEach { points.add(it) }
    if (points.size < 3) {
        tags.take(3 - points.size).forEach { tag ->
            points.add("Key topic: $tag")
        }
    }
    if (points.isEmpty()) {
        points.add("Read the brief, then open the original for full context.")
        points.add("Published by ${publisher.name}.")
        points.add("Category: ${category.displayName}.")
    }
    return points.take(3)
}
