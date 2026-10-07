package com.prod.contentnews.core.model

fun UserNewsPreferences.forIndiaEdition(): UserNewsPreferences =
    if (region == NewsRegion.India) this else copy(region = NewsRegion.India, city = null, state = null)

/** Read projection only: preserves the stored native-language choice for later. */
fun UserNewsPreferences.forEnglishLaunch(): UserNewsPreferences =
    if (language == AppLanguage.English) this else copy(language = AppLanguage.English)
