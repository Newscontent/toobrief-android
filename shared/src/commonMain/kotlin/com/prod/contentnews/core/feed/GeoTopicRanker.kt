package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.CountryPacks
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences

/**
 * For You mix when India hyperlocal is available:
 * - city set: ~70% near you, ~15% national, ~15% world
 * - India only: ~55% near you, ~20% national, ~25% world/fresh
 * Technology interests never fill empty local slots.
 */
object GeoTopicRanker {
    private const val FIRST_PAGE_SIZE = 20
    private const val MAX_PUBLISHER_ON_FIRST_PAGE = 2

    fun rankForYou(
        articles: List<Article>,
        preferences: UserNewsPreferences,
    ): List<Article> {
        if (articles.size <= 1) return articles
        val resolved = articles
            .distinctBy { it.id }
            .map { it.resolvedAgainst(preferences) }
        val favoriteCategories = favoriteCategories(preferences)
        val hasLocal = CountryPacks.hasHyperlocal(preferences.region)
        val hasCity = !preferences.city?.trim().isNullOrBlank()
        val userCity = preferences.city?.trim().orEmpty()
        val userState = preferences.state?.trim().orEmpty()

        val near = ArrayDeque(
            resolved.filter {
                hasLocal && (it.geoScope == GeoScope.Hyperlocal || it.geoScope == GeoScope.Local)
            }.sortedWith(nearYouComparator(userCity, userState)),
        )
        val civicNational = ArrayDeque(
            resolved.filter { article ->
                article.geoScope == GeoScope.National && !article.isTechSideDish()
            }.sortedWith(
                compareByDescending<Article> { it.isTrending }
                    .then(bandComparator()),
            ),
        )
        val worldTopics = ArrayDeque(
            resolved.filter { article ->
                article.geoScope == GeoScope.World ||
                    (article.category in favoriteCategories && article.isTechSideDish())
            }.sortedWith(bandComparator()),
        )
        val freshness = ArrayDeque(
            resolved.sortedByDescending { it.publishedAtEpochMillis },
        )
        val used = HashSet<String>()
        val out = ArrayList<Article>(resolved.size)
        val overflow = ArrayList<Article>()

        fun takeFrom(queue: ArrayDeque<Article>, count: Int, capFirstPagePublishers: Boolean = false) {
            var taken = 0
            while (taken < count && queue.isNotEmpty()) {
                val next = queue.removeFirst()
                if (next.id in used) continue
                if (capFirstPagePublishers && out.size < FIRST_PAGE_SIZE) {
                    val repeats = out.count { it.publisher.id == next.publisher.id }
                    if (repeats >= MAX_PUBLISHER_ON_FIRST_PAGE) {
                        overflow.add(next)
                        continue
                    }
                }
                used.add(next.id)
                out.add(next)
                taken++
            }
        }

        fun fillBand(count: Int, vararg queues: ArrayDeque<Article>) {
            val before = out.size
            for (queue in queues) {
                takeFrom(queue, count - (out.size - before), capFirstPagePublishers = true)
            }
        }

        val slice = minOf(FIRST_PAGE_SIZE, resolved.size)
        // India + city: lean hard into hyperlocal/local, keep national + world as the rest.
        val nearQuota = when {
            !hasLocal -> 0
            hasCity -> (slice * 0.70).toInt().coerceAtLeast(1)
            else -> (slice * 0.55).toInt().coerceAtLeast(1)
        }
        val nationalQuota = when {
            hasLocal && hasCity -> (slice * 0.15).toInt().coerceAtLeast(1)
            hasLocal -> (slice * 0.20).toInt().coerceAtLeast(1)
            else -> (slice * 0.25).toInt().coerceAtLeast(1)
        }
        val worldQuota = (slice - nearQuota - nationalQuota).coerceAtLeast(0)
            .let { remaining ->
                val target = when {
                    hasLocal && hasCity -> (slice * 0.15).toInt().coerceAtLeast(1)
                    hasLocal -> (slice * 0.20).toInt().coerceAtLeast(1)
                    else -> (slice * 0.25).toInt().coerceAtLeast(1)
                }
                minOf(target, remaining)
            }
        val freshQuota = (slice - nearQuota - nationalQuota - worldQuota).coerceAtLeast(0)
        fillBand(nearQuota, near, civicNational)
        fillBand(nationalQuota, civicNational)
        fillBand(worldQuota, worldTopics)
        fillBand(freshQuota, freshness, civicNational, worldTopics)
        takeFrom(civicNational, Int.MAX_VALUE)
        takeFrom(worldTopics, Int.MAX_VALUE)
        takeFrom(freshness, Int.MAX_VALUE)
        takeFrom(near, Int.MAX_VALUE)
        overflow.forEach { article ->
            if (article.id !in used) {
                used.add(article.id)
                out.add(article)
            }
        }
        return out
    }

    private fun Article.isTechSideDish(): Boolean = category in TECH_SIDE_DISH

    private fun favoriteCategories(preferences: UserNewsPreferences): Set<NewsCategory> {
        val labels = preferences.favoriteTopics
        if (labels.isEmpty()) return emptySet()
        return buildSet {
            InterestCard.entries.forEach { card ->
                if (card.label in labels || card.categories.any { it.displayName in labels }) {
                    addAll(card.categories)
                }
            }
            NewsCategory.entries.forEach { category ->
                if (category.displayName in labels || category.name in labels) add(category)
            }
        }
    }

    private fun nearYouComparator(userCity: String, userState: String): Comparator<Article> =
        compareByDescending<Article> { article ->
            when (article.geoScope) {
                GeoScope.Hyperlocal -> 2
                GeoScope.Local -> 1
                else -> 0
            }
        }.thenByDescending { article ->
            placeMatchScore(article, userCity, userState)
        }.then(bandComparator())

    private fun placeMatchScore(article: Article, userCity: String, userState: String): Int {
        var score = 0
        if (userCity.isNotBlank() &&
            article.geoCity?.equals(userCity, ignoreCase = true) == true
        ) {
            score += 2
        }
        if (userState.isNotBlank() &&
            article.geoState?.equals(userState, ignoreCase = true) == true
        ) {
            score += 1
        }
        return score
    }

    private fun bandComparator(): Comparator<Article> =
        compareByDescending<Article> { it.publishedAtEpochMillis }
            .thenBy { it.publisher.id }

    private val TECH_SIDE_DISH: Set<NewsCategory> = setOf(
        NewsCategory.Technology,
        NewsCategory.ArtificialIntelligence,
        NewsCategory.MachineLearning,
        NewsCategory.Nvidia,
        NewsCategory.OpenAI,
        NewsCategory.Anthropic,
        NewsCategory.Google,
        NewsCategory.Microsoft,
        NewsCategory.Apple,
        NewsCategory.Meta,
        NewsCategory.Cloud,
        NewsCategory.Programming,
        NewsCategory.DeveloperTools,
        NewsCategory.OpenSource,
        NewsCategory.Cybersecurity,
        NewsCategory.Gadgets,
        NewsCategory.Semiconductors,
        NewsCategory.Internet,
        NewsCategory.Robotics,
    )
}
