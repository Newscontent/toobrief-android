package com.prod.contentnews.core.model

data class IndiaState(
    val englishName: String,
    val nativeName: String = englishName,
)

object IndiaStateCatalog {
    val states: List<IndiaState> = IndiaCityCatalog.cities
        .map { it.state }
        .distinct()
        .sorted()
        .map { name -> IndiaState(englishName = name, nativeName = name) }

    fun firstCity(state: String): String? {
        val needle = state.trim()
        if (needle.isBlank()) return null
        return IndiaCityCatalog.cities
            .firstOrNull { it.state.equals(needle, ignoreCase = true) }
            ?.name
    }

    fun nativeName(state: IndiaState, language: AppLanguage): String {
        if (language == AppLanguage.English) return state.englishName
        return state.nativeName
    }
}
