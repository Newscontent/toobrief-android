package com.prod.contentnews.core.model

fun UserNewsPreferences.forIndiaEdition(): UserNewsPreferences =
    if (region == NewsRegion.India) this else copy(region = NewsRegion.India, city = null, state = null)