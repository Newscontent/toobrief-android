package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.CountryPacks
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.InterestCard
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS
import com.prod.contentnews.core.network.RSS_UNDATED_TAG
import kotlin.math.exp
import kotlin.time.Clock

/**
 * Home "Trending" ranker: India politics + local/hyperlocal + entertainment mix.
 * Technology never fills this strip — that lives in the Technology hub.
 */
object TrendingRanker {
    private const val FIRST_PAGE_SIZE = 20
    private const val MAX_PUBLISHER_ON_FIRST_PAGE = 2
    private const val MUST_SEE_HEAT = 55f
    private const val CLUSTER_MUST_SEE_SIZE = 2

    fun rank(
        articles: List<Article>,
        preferences: UserNewsPreferences,
        categoryDwellBoosts: Map<String, Float> = SessionDwellBoosts.snapshot(),
        nowEpochMillis: Long = Clock.System.now().toEpochMilliseconds(),
    ): List<Article> {
        val allowed = TrendingHomePolicy.filterForTrendingHome(articles, preferences)
            .distinctBy { it.id }
            .map { it.resolvedAgainst(preferences) }
        if (allowed.size <= 1) return allowed

        val clusterSizes = clusterSizes(allowed)
        val favoriteCategories = favoriteCategories(preferences)
            .filterNot { TrendingHomePolicy.isTechCategory(it) }
            .toSet()
        val hasLocal = CountryPacks.hasHyperlocal(preferences.region)
        val hasCity = !preferences.city?.trim().isNullOrBlank()
        val userCity = preferences.city?.trim().orEmpty()
        val userState = preferences.state?.trim().orEmpty()

        data class Scored(val article: Article, val heat: Float)

        val scored = allowed.map { article ->
            Scored(
                article = article,
                heat = heatScore(
                    article = article,
                    preferences = preferences,
                    clusterSize = clusterSizes[headlineStem(article.headline)] ?: 1,
                    favoriteCategories = favoriteCategories,
                    categoryDwellBoosts = categoryDwellBoosts,
                    nowEpochMillis = nowEpochMillis,
                ),
            )
        }

        fun isMustSee(item: Scored): Boolean {
            val cluster = clusterSizes[headlineStem(item.article.headline)] ?: 1
            return item.heat >= MUST_SEE_HEAT || cluster >= CLUSTER_MUST_SEE_SIZE
        }

        fun isNear(article: Article): Boolean =
            hasLocal && (
                article.geoScope == GeoScope.Hyperlocal ||
                    article.geoScope == GeoScope.Local
                )

        fun isEntertainment(article: Article): Boolean =
            TrendingHomePolicy.isEntertainment(article.category)

        fun isPolitics(article: Article): Boolean =
            TrendingHomePolicy.isPolitics(article.category)

        val mustSee = ArrayDeque(
            scored.filter { isMustSee(it) }
                .sortedByDescending { it.heat }
                .map { it.article },
        )
        val near = ArrayDeque(
            scored.filter { isNear(it.article) }
                .sortedWith(
                    compareByDescending<Scored> { it.heat }
                        .thenByDescending {
                            placeMatchScore(it.article, userCity, userState)
                        },
                )
                .map { it.article },
        )
        val politics = ArrayDeque(
            scored.filter { isPolitics(it.article) && !isNear(it.article) }
                .sortedByDescending { it.heat }
                .map { it.article },
        )
        val entertainment = ArrayDeque(
            scored.filter { isEntertainment(it.article) }
                .sortedByDescending { it.heat }
                .map { it.article },
        )
        val byHeat = ArrayDeque(
            scored.sortedByDescending { it.heat }.map { it.article },
        )

        val used = HashSet<String>()
        val out = ArrayList<Article>(allowed.size)
        val overflow = ArrayList<Article>()

        fun takeFrom(queue: ArrayDeque<Article>, count: Int, capFirstPagePublishers: Boolean = true) {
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

        val slice = minOf(FIRST_PAGE_SIZE, allowed.size)
        // ~30% local, ~25% politics, ~25% entertainment, rest heat.
        val localQuota = when {
            hasLocal && hasCity -> (slice * 0.30).toInt().coerceAtLeast(1)
            hasLocal -> (slice * 0.20).toInt().coerceAtLeast(1)
            else -> 0
        }
        val politicsQuota = (slice * 0.25).toInt().coerceAtLeast(1)
        val entertainmentQuota = (slice * 0.25).toInt().coerceAtLeast(1)
        val mustQuota = (slice * 0.15).toInt().coerceAtLeast(0)
        val heatQuota = (
            slice - localQuota - politicsQuota - entertainmentQuota - mustQuota
            ).coerceAtLeast(0)

        takeFrom(near, localQuota)
        takeFrom(politics, politicsQuota)
        takeFrom(entertainment, entertainmentQuota)
        takeFrom(mustSee, mustQuota)
        takeFrom(byHeat, heatQuota)
        takeFrom(near, Int.MAX_VALUE)
        takeFrom(politics, Int.MAX_VALUE)
        takeFrom(entertainment, Int.MAX_VALUE)
        takeFrom(mustSee, Int.MAX_VALUE)
        takeFrom(byHeat, Int.MAX_VALUE)
        overflow.forEach { article ->
            if (article.id !in used) {
                used.add(article.id)
                out.add(article)
            }
        }
        return out
    }

    /** Exposed for tests — 0..100-ish heat. */
    fun heatScore(
        article: Article,
        preferences: UserNewsPreferences,
        clusterSize: Int,
        favoriteCategories: Set<NewsCategory>,
        categoryDwellBoosts: Map<String, Float>,
        nowEpochMillis: Long,
    ): Float {
        var score = 0f
        val undated = RSS_UNDATED_TAG in article.tags ||
            article.publishedAtEpochMillis <= RSS_UNDATED_PUBLISHED_AT_EPOCH_MILLIS
        if (!undated) {
            val ageHours = ((nowEpochMillis - article.publishedAtEpochMillis).coerceAtLeast(0L)) / 3_600_000.0
            score += (42.0 * exp(-ageHours / 18.0)).toFloat()
        }
        if (article.isTrending) score += 18f
        if (article.recommendationReason.equals("viral", ignoreCase = true)) score += 10f
        if (clusterSize >= 2) score += 12f + (clusterSize - 2).coerceAtMost(3) * 4f

        when (article.geoScope) {
            GeoScope.Hyperlocal -> score += 14f
            GeoScope.Local -> score += 10f
            GeoScope.National -> score += 4f
            GeoScope.World -> score += 1f
        }
        val userCity = preferences.city?.trim().orEmpty()
        val userState = preferences.state?.trim().orEmpty()
        score += placeMatchScore(article, userCity, userState) * 3f

        if (TrendingHomePolicy.isPolitics(article.category)) score += 10f
        if (TrendingHomePolicy.isEntertainment(article.category)) score += 9f
        if (article.category in TrendingHomePolicy.localCivicCategories) score += 6f
        if (article.category in favoriteCategories) score += 6f
        if (article.publisher.id in preferences.favoritePublisherIds) score += 8f
        score += (categoryDwellBoosts[article.category.displayName] ?: 0f).coerceAtMost(8f)

        return score
    }

    internal fun headlineStem(headline: String): String =
        headline.lowercase()
            .replace(Regex("[^a-z0-9\\s\\u0900-\\u097F]"), " ")
            .split(Regex("\\s+"))
            .filter { it.length > 2 }
            .take(6)
            .joinToString(" ")

    private fun clusterSizes(articles: List<Article>): Map<String, Int> {
        val counts = HashMap<String, Int>()
        articles.forEach { article ->
            val stem = headlineStem(article.headline)
            if (stem.isBlank()) return@forEach
            counts[stem] = (counts[stem] ?: 0) + 1
        }
        return counts
    }

    private fun favoriteCategories(preferences: UserNewsPreferences): Set<NewsCategory> {
        val labels = InterestCard.expandFavoriteLabels(preferences.favoriteTopics)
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
}

/**
 * In-session category dwell soft-boosts for [TrendingRanker].
 * Not persisted — resets when the process dies.
 */
object SessionDwellBoosts {
    private val boosts = mutableMapOf<String, Float>()

    fun recordDwell(category: NewsCategory, dwellMs: Long) {
        if (dwellMs < 1_500L) return
        val key = category.displayName
        val add = (dwellMs / 5_000f).coerceIn(0.2f, 2f)
        boosts[key] = ((boosts[key] ?: 0f) + add).coerceAtMost(8f)
    }

    fun snapshot(): Map<String, Float> = boosts.toMap()

    /** Test / debug reset. */
    fun clear() {
        boosts.clear()
    }
}
