package com.prod.contentnews.util

import com.prod.contentnews.core.model.Article

/**
 * Explain-mode payload: 3 takeaways + optional one-question quiz.
 * Falls back to derived bullets when AI fields are empty so every card can teach.
 */
data class ExplainContent(
    val takeaways: List<String>,
    val quizPrompt: String?,
    val quizOptions: List<String>,
    val quizAnswerIndex: Int?,
)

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

    return if (hasQuiz) {
        ExplainContent(
            takeaways = bullets,
            quizPrompt = prompt,
            quizOptions = options,
            quizAnswerIndex = answer,
        )
    } else {
        val fallback = deriveQuiz()
        ExplainContent(
            takeaways = bullets,
            quizPrompt = fallback.first,
            quizOptions = fallback.second,
            quizAnswerIndex = fallback.third,
        )
    }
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

private fun Article.deriveQuiz(): Triple<String, List<String>, Int> {
    val correct = category.displayName
    val distractors = listOf(
        "Sports",
        "Entertainment",
        "Technology",
        "Finance",
        "Education",
        "World News",
    ).filter { it != correct }.shuffled().take(3)
    val options = (listOf(correct) + distractors).shuffled()
    return Triple(
        "This story is mainly about which area?",
        options,
        options.indexOf(correct).coerceAtLeast(0),
    )
}
