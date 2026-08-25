package com.prod.contentnews.core.model

data class IndiaCity(
    val name: String,
    val state: String,
    val languages: Set<AppLanguage>,
)

object IndiaCityCatalog {
    val cities: List<IndiaCity> = listOf(
        IndiaCity("Mumbai", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi, AppLanguage.English)),
        IndiaCity("Pune", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi, AppLanguage.English)),
        IndiaCity("Nagpur", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi)),
        IndiaCity("Nashik", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi)),
        IndiaCity("Thane", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi)),
        IndiaCity("Navi Mumbai", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi)),
        IndiaCity("Aurangabad", "Maharashtra", setOf(AppLanguage.Marathi, AppLanguage.Hindi)),
        IndiaCity("Hyderabad", "Telangana", setOf(AppLanguage.Telugu, AppLanguage.Hindi, AppLanguage.Urdu, AppLanguage.English)),
        IndiaCity("Warangal", "Telangana", setOf(AppLanguage.Telugu)),
        IndiaCity("Vijayawada", "Andhra Pradesh", setOf(AppLanguage.Telugu)),
        IndiaCity("Visakhapatnam", "Andhra Pradesh", setOf(AppLanguage.Telugu, AppLanguage.English)),
        IndiaCity("Guntur", "Andhra Pradesh", setOf(AppLanguage.Telugu)),
        IndiaCity("Tirupati", "Andhra Pradesh", setOf(AppLanguage.Telugu)),
        IndiaCity("Kochi", "Kerala", setOf(AppLanguage.Malayalam, AppLanguage.English)),
        IndiaCity("Thiruvananthapuram", "Kerala", setOf(AppLanguage.Malayalam, AppLanguage.English)),
        IndiaCity("Kozhikode", "Kerala", setOf(AppLanguage.Malayalam)),
        IndiaCity("Thrissur", "Kerala", setOf(AppLanguage.Malayalam)),
        IndiaCity("Kannur", "Kerala", setOf(AppLanguage.Malayalam)),
        IndiaCity("Delhi", "Delhi", setOf(AppLanguage.Hindi, AppLanguage.Urdu, AppLanguage.English)),
        IndiaCity("Noida", "Uttar Pradesh", setOf(AppLanguage.Hindi, AppLanguage.English)),
        IndiaCity("Ghaziabad", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Lucknow", "Uttar Pradesh", setOf(AppLanguage.Hindi, AppLanguage.Urdu)),
        IndiaCity("Kanpur", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Varanasi", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Prayagraj", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Jaipur", "Rajasthan", setOf(AppLanguage.Hindi)),
        IndiaCity("Jodhpur", "Rajasthan", setOf(AppLanguage.Hindi)),
        IndiaCity("Bhopal", "Madhya Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Indore", "Madhya Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Patna", "Bihar", setOf(AppLanguage.Hindi)),
        IndiaCity("Ranchi", "Jharkhand", setOf(AppLanguage.Hindi)),
        IndiaCity("Raipur", "Chhattisgarh", setOf(AppLanguage.Hindi)),
        IndiaCity("Chandigarh", "Chandigarh", setOf(AppLanguage.Hindi, AppLanguage.Punjabi, AppLanguage.English)),
        IndiaCity("Bengaluru", "Karnataka", setOf(AppLanguage.Kannada, AppLanguage.English, AppLanguage.Hindi, AppLanguage.Telugu)),
        IndiaCity("Mysuru", "Karnataka", setOf(AppLanguage.Kannada)),
        IndiaCity("Mangaluru", "Karnataka", setOf(AppLanguage.Kannada)),
        IndiaCity("Hubballi", "Karnataka", setOf(AppLanguage.Kannada)),
        IndiaCity("Chennai", "Tamil Nadu", setOf(AppLanguage.Tamil, AppLanguage.English, AppLanguage.Telugu)),
        IndiaCity("Coimbatore", "Tamil Nadu", setOf(AppLanguage.Tamil)),
        IndiaCity("Madurai", "Tamil Nadu", setOf(AppLanguage.Tamil)),
        IndiaCity("Tiruchirappalli", "Tamil Nadu", setOf(AppLanguage.Tamil)),
        IndiaCity("Kolkata", "West Bengal", setOf(AppLanguage.Bengali, AppLanguage.English, AppLanguage.Hindi)),
        IndiaCity("Howrah", "West Bengal", setOf(AppLanguage.Bengali)),
        IndiaCity("Asansol", "West Bengal", setOf(AppLanguage.Bengali)),
        IndiaCity("Siliguri", "West Bengal", setOf(AppLanguage.Bengali)),
        IndiaCity("Ahmedabad", "Gujarat", setOf(AppLanguage.Gujarati, AppLanguage.Hindi, AppLanguage.English)),
        IndiaCity("Surat", "Gujarat", setOf(AppLanguage.Gujarati, AppLanguage.Hindi)),
        IndiaCity("Vadodara", "Gujarat", setOf(AppLanguage.Gujarati)),
        IndiaCity("Rajkot", "Gujarat", setOf(AppLanguage.Gujarati)),
        IndiaCity("Goa", "Goa", setOf(AppLanguage.Marathi, AppLanguage.English)),
        IndiaCity("Ghazipur", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Jaunpur", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Mau", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Mirzapur", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Sonbhadra", "Uttar Pradesh", setOf(AppLanguage.Hindi)),
        IndiaCity("Amritsar", "Punjab", setOf(AppLanguage.Punjabi, AppLanguage.Hindi)),
        IndiaCity("Ludhiana", "Punjab", setOf(AppLanguage.Punjabi, AppLanguage.Hindi)),
        IndiaCity("Jalandhar", "Punjab", setOf(AppLanguage.Punjabi)),
        IndiaCity("Patiala", "Punjab", setOf(AppLanguage.Punjabi)),
        IndiaCity("Bhubaneswar", "Odisha", setOf(AppLanguage.Odia, AppLanguage.English)),
        IndiaCity("Cuttack", "Odisha", setOf(AppLanguage.Odia)),
        IndiaCity("Rourkela", "Odisha", setOf(AppLanguage.Odia)),
        IndiaCity("Puri", "Odisha", setOf(AppLanguage.Odia)),
        IndiaCity("Guwahati", "Assam", setOf(AppLanguage.Assamese, AppLanguage.English)),
        IndiaCity("Dibrugarh", "Assam", setOf(AppLanguage.Assamese)),
        IndiaCity("Silchar", "Assam", setOf(AppLanguage.Assamese, AppLanguage.Bengali)),
        IndiaCity("Jorhat", "Assam", setOf(AppLanguage.Assamese)),
    )

    fun stateForCity(city: String?): String? {
        val needle = city?.trim().orEmpty()
        if (needle.isBlank()) return null
        return cities.firstOrNull { it.name.equals(needle, ignoreCase = true) }?.state
    }

    fun resolveCityAndState(
        city: String?,
        previousState: String? = null,
    ): Pair<String?, String?> {
        val resolvedCity = city?.trim()?.takeIf { it.isNotEmpty() }?.take(80)
        if (resolvedCity == null) return null to previousState
        return resolvedCity to (stateForCity(resolvedCity) ?: previousState)
    }

    fun suggestedFor(language: AppLanguage): List<IndiaCity> {
        val matched = cities.filter { city -> language in city.languages }
        if (matched.isNotEmpty()) return matched
        return cities.filter { city -> AppLanguage.English in city.languages }
    }

    fun defaultRegion(language: AppLanguage): NewsRegion =
        if (language == AppLanguage.English) NewsRegion.India else NewsRegion.India
}
