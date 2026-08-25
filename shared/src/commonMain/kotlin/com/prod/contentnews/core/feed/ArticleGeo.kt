package com.prod.contentnews.core.feed

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.core.network.RssTier

internal fun Article.resolvedAgainst(
    preferences: UserNewsPreferences,
    sourceTier: RssTier? = null,
    sourceCities: Set<String> = emptySet(),
    sourceStates: Set<String> = emptySet(),
): Article {
    val haystack = "$headline $summary"
    val userCity = preferences.city?.trim().orEmpty()
    val userState = preferences.state?.trim().orEmpty().ifBlank {
        IndiaCityCatalog.stateForCity(preferences.city).orEmpty()
    }
    val userCountry = preferences.region.code

    val cityHit = userCity.isNotBlank() && (
        containsIgnoreCase(haystack, userCity) ||
            sourceCities.any { it.equals(userCity, ignoreCase = true) } ||
            CITY_NATIVE_HINTS[userCity].orEmpty().any { haystack.contains(it) }
        )
    val stateHit = userState.isNotBlank() && (
        containsIgnoreCase(haystack, userState) ||
            sourceStates.any { it.equals(userState, ignoreCase = true) }
        )

    val inferredCountry = when {
        countryCode.isNotBlank() && countryCode != "global" -> countryCode
        countryCode == "global" -> "global"
        sourceTier != null -> "in"
        else -> countryCode.ifBlank { "global" }
    }

    val sourceLocalMatchesUser = sourceTier == RssTier.Local && (
        (userCity.isNotBlank() && sourceCities.any { it.equals(userCity, ignoreCase = true) }) ||
            (userState.isNotBlank() && sourceStates.any { it.equals(userState, ignoreCase = true) })
        )

    val scope = when {
        category == NewsCategory.WorldNews -> GeoScope.World
        inferredCountry != "global" &&
            inferredCountry != userCountry &&
            preferences.region != NewsRegion.Global -> GeoScope.World
        // Local RSS for the user's city, or headline/city hit → hyperlocal.
        cityHit || (sourceLocalMatchesUser && userCity.isNotBlank() &&
            sourceCities.any { it.equals(userCity, ignoreCase = true) }) -> GeoScope.Hyperlocal
        // Local RSS for the user's state (or state hit in text) → local.
        stateHit || sourceLocalMatchesUser ||
            (sourceTier == RssTier.Local && userCity.isBlank() && userState.isBlank()) ->
            GeoScope.Local
        // Keep API/cache local tags when they already match the user's city or state.
        (geoScope == GeoScope.Hyperlocal || geoScope == GeoScope.Local) &&
            (
                (userCity.isNotBlank() && geoCity?.equals(userCity, ignoreCase = true) == true) ||
                    (userState.isNotBlank() && geoState?.equals(userState, ignoreCase = true) == true) ||
                    (userCity.isBlank() && userState.isBlank())
                ) ->
            if (userCity.isNotBlank() && geoCity?.equals(userCity, ignoreCase = true) == true) {
                GeoScope.Hyperlocal
            } else {
                GeoScope.Local
            }
        inferredCountry == "global" && sourceTier == null -> GeoScope.World
        inferredCountry == "global" -> GeoScope.World
        else -> GeoScope.National
    }

    val city = geoCity ?: sourceCities.firstOrNull { it.equals(userCity, ignoreCase = true) }
        ?: userCity.takeIf { cityHit || (sourceLocalMatchesUser && userCity.isNotBlank()) }
    val state = geoState ?: sourceStates.firstOrNull { it.equals(userState, ignoreCase = true) }
        ?: userState.takeIf { stateHit || sourceTier == RssTier.Local || sourceLocalMatchesUser }

    return copy(
        geoScope = scope,
        countryCode = inferredCountry,
        geoCity = city?.takeIf { it.isNotBlank() },
        geoState = state?.takeIf { it.isNotBlank() },
        isTrending = isTrending ||
            recommendationReason.equals("viral", ignoreCase = true) ||
            tags.any { it.equals("trending", ignoreCase = true) || it.equals("viral", ignoreCase = true) },
    )
}

private fun containsIgnoreCase(haystack: String, needle: String): Boolean {
    if (needle.isBlank()) return false
    return haystack.contains(needle, ignoreCase = true)
}

private val CITY_NATIVE_HINTS = mapOf(
    "Delhi" to listOf("दिल्ली", "NCR"),
    "Mumbai" to listOf("मुंबई"),
    "Pune" to listOf("पुणे"),
    "Hyderabad" to listOf("हैदराबाद", "హైదరాబాద్"),
    "Bengaluru" to listOf("ಬೆಂಗಳೂರು", "बेंगलुरु"),
    "Chennai" to listOf("சென்னை"),
    "Kolkata" to listOf("কলকাতা"),
    "Kochi" to listOf("कोच्चि", "കൊച്ചി"),
    "Ahmedabad" to listOf("અમદાવાદ"),
    "Lucknow" to listOf("लखनऊ"),
)
