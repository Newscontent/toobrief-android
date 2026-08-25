package com.prod.contentnews.core.model

/**
 * Per-country feed pack. Ranking uses the same geo waterfall everywhere;
 * only India currently has a city catalog and local RSS.
 */
data class CountryPack(
    val region: NewsRegion,
    val languages: List<AppLanguage>,
    val hasHyperlocal: Boolean,
)

object CountryPacks {
    fun forRegion(region: NewsRegion): CountryPack = when (region) {
        NewsRegion.India -> CountryPack(
            region = region,
            languages = AppLanguage.launchLanguages,
            hasHyperlocal = true,
        )
        NewsRegion.UnitedStates -> CountryPack(
            region = region,
            languages = listOf(AppLanguage.English),
            hasHyperlocal = false,
        )
        NewsRegion.UnitedKingdom -> CountryPack(
            region = region,
            languages = listOf(AppLanguage.English),
            hasHyperlocal = false,
        )
        NewsRegion.Germany -> CountryPack(
            region = region,
            languages = listOf(AppLanguage.English),
            hasHyperlocal = false,
        )
        NewsRegion.Europe, NewsRegion.Global -> CountryPack(
            region = region,
            languages = listOf(AppLanguage.English),
            hasHyperlocal = false,
        )
    }

    fun hasHyperlocal(region: NewsRegion): Boolean = forRegion(region).hasHyperlocal
}
