package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory

internal enum class RssTier { National, Local, Section }

/**
 * Indic launch-language RSS. Fetch only a small city-aware
 * subset per request so the first page stays fast. Cards are headline +
 * excerpt + image + link-out.
 */
internal data class VernacularRssSource(
    val publisherId: String,
    val publisherName: String,
    val homeUrl: String,
    val rssUrl: String,
    val language: AppLanguage,
    val category: NewsCategory,
    val states: Set<String> = emptySet(),
    val cities: Set<String> = emptySet(),
    val isPhotoFeed: Boolean = false,
    val allowWithoutImage: Boolean = false,
    val isVideoFeed: Boolean = false,
    val tier: RssTier = RssTier.National,
)

internal object VernacularRssCatalog {
    private const val MAX_FEEDS_DEFAULT = 8
    private const val MAX_FEEDS_WITH_PLACE = 14

    val sources: List<VernacularRssSource>
        get() = hindiNational + hindiLocal + hindiSections +
            teluguNational + teluguLocal + teluguSections +
            marathiNational + marathiLocal + marathiSections +
            malayalamNational + malayalamLocal +
            tamilNational + tamilLocal + tamilSections +
            kannadaNational + kannadaLocal + kannadaSections +
            bengaliNational + bengaliLocal + bengaliSections +
            gujaratiNational + gujaratiLocal + gujaratiSections +
            punjabiNational + punjabiLocal + punjabiSections +
            odiaNational + odiaLocal + odiaSections +
            assameseNational + assameseLocal + assameseSections +
            urduNational

    fun feedsFor(
        language: AppLanguage,
        city: String?,
        state: String? = null,
    ): List<VernacularRssSource> {
        val forLanguage = sources.filter { source -> source.language == language }
        if (forLanguage.isEmpty()) return emptyList()
        val resolvedCity = city?.trim().orEmpty()
        var resolvedState = state?.trim().orEmpty()
        if (resolvedState.isBlank()) {
            resolvedState = IndiaCityCatalog.cities
                .firstOrNull { it.name.equals(resolvedCity, ignoreCase = true) }
                ?.state
                .orEmpty()
        }
        if (resolvedState.isBlank() && resolvedCity.isBlank()) {
            resolvedState = defaultState(language)
        }
        val hasPlace = resolvedCity.isNotBlank() || resolvedState.isNotBlank()
        val maxFeeds = if (hasPlace) MAX_FEEDS_WITH_PLACE else MAX_FEEDS_DEFAULT
        val local = forLanguage.filter { source ->
            source.tier == RssTier.Local && matchesPlace(source, resolvedCity, resolvedState)
        }
        // Prefer city-tagged local feeds first so hyperlocal inventory is denser.
        val cityLocal = if (resolvedCity.isNotBlank()) {
            local.filter { source ->
                source.cities.any { it.equals(resolvedCity, ignoreCase = true) }
            }
        } else {
            emptyList()
        }
        val stateLocal = local.filter { source -> source !in cityLocal }
        val orderedLocal = cityLocal + stateLocal
        val national = forLanguage.filter { it.tier == RssTier.National }
        val sections = forLanguage.filter { it.tier == RssTier.Section }
        val seeded = if (hasPlace) {
            (orderedLocal.take(8) + national.take(3) + sections.take(2))
        } else {
            (orderedLocal.take(3) + national.take(3) + sections.take(2))
        }.distinctBy { it.rssUrl }
        val rest = (orderedLocal + national + sections)
            .distinctBy { it.rssUrl }
            .filter { candidate -> seeded.none { it.rssUrl == candidate.rssUrl } }
        return (seeded + rest).take(maxFeeds)
    }

    fun localFeedsFor(
        language: AppLanguage,
        city: String?,
        state: String? = null,
    ): List<VernacularRssSource> =
        feedsFor(language, city, state).filter { source -> source.tier == RssTier.Local }

    fun indicLanguageForPlace(city: String?, state: String?): AppLanguage {
        val resolvedCity = city?.trim().orEmpty()
        val resolvedState = state?.trim().orEmpty().ifBlank {
            IndiaCityCatalog.stateForCity(resolvedCity).orEmpty()
        }
        val fromCity = IndiaCityCatalog.cities
            .firstOrNull { it.name.equals(resolvedCity, ignoreCase = true) }
            ?.languages
            ?.firstOrNull { language -> !language.usesLatinTypography }
        if (fromCity != null) return fromCity
        val fromState = IndiaCityCatalog.cities
            .firstOrNull { it.state.equals(resolvedState, ignoreCase = true) }
            ?.languages
            ?.firstOrNull { language -> !language.usesLatinTypography }
        return fromState ?: AppLanguage.Hindi
    }

    private fun defaultState(language: AppLanguage): String = when (language) {
        AppLanguage.Telugu -> "Telangana"
        AppLanguage.Marathi -> "Maharashtra"
        AppLanguage.Malayalam -> "Kerala"
        AppLanguage.Tamil -> "Tamil Nadu"
        AppLanguage.Kannada -> "Karnataka"
        AppLanguage.Bengali -> "West Bengal"
        AppLanguage.Gujarati -> "Gujarat"
        AppLanguage.Punjabi -> "Punjab"
        AppLanguage.Odia -> "Odisha"
        AppLanguage.Assamese -> "Assam"
        AppLanguage.Urdu -> "Delhi"
        else -> ""
    }

    private fun matchesPlace(source: VernacularRssSource, city: String, state: String): Boolean {
        if (city.isNotBlank() && source.cities.any { it.equals(city, ignoreCase = true) }) return true
        if (state.isNotBlank() && source.states.any { it.equals(state, ignoreCase = true) }) return true
        return false
    }

    private val hindiNational = listOf(
        abp("abp-home", "https://www.abplive.com/home/feed", NewsCategory.DistrictNews, RssTier.National),
        liveHindustan(
            "lh-national",
            "https://api.livehindustan.com/feeds/rss/national/rssfeed.xml",
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        pib("pib-hi", AppLanguage.Hindi, lang = 2, reg = 3, category = NewsCategory.GovernmentPolicies),
        pibPhoto("pib-hi-photo", AppLanguage.Hindi, lang = 2, reg = 3),
        ddNews("dd-top", "https://ddnews.gov.in/category/top-stories/feed/", NewsCategory.DistrictNews, RssTier.National),
        ddNews("dd-states", "https://ddnews.gov.in/category/states/feed/", NewsCategory.DistrictNews, RssTier.National),
    )

    private val hindiLocal = listOf(
        abpState("abp-up", "https://www.abplive.com/news/states/up-uk/feed", "Uttar Pradesh", "Uttarakhand"),
        abpState("abp-bihar", "https://www.abplive.com/news/states/bihar/feed", "Bihar"),
        abpState("abp-delhi", "https://www.abplive.com/news/states/delhi-ncr/feed", "Delhi"),
        abpState("abp-mh", "https://www.abplive.com/news/states/maharashtra/feed", "Maharashtra"),
        abpState("abp-rj", "https://www.abplive.com/news/states/rajasthan/feed", "Rajasthan"),
        abpState("abp-mp", "https://www.abplive.com/news/states/madhya-pradesh/feed", "Madhya Pradesh"),
        abpState("abp-hr", "https://www.abplive.com/news/states/haryana/feed", "Haryana"),
        abpState("abp-pb", "https://www.abplive.com/news/states/punjab/feed", "Punjab"),
        abpState("abp-gj", "https://www.abplive.com/news/states/gujarat/feed", "Gujarat"),
        abpState("abp-cg", "https://www.abplive.com/news/states/chhattisgarh/feed", "Chhattisgarh"),
        abpState("abp-jk", "https://www.abplive.com/news/states/jammu-and-kashmir/feed", "Jammu and Kashmir"),
        abpState("abp-hp", "https://www.abplive.com/news/states/himachal-pradesh/feed", "Himachal Pradesh"),
        abpState("abp-jh", "https://www.abplive.com/news/states/jharkhand/feed", "Jharkhand"),
        liveHindustan(
            "lh-jk",
            "https://api.livehindustan.com/feeds/rss/jammu-and-kashmir/rssfeed.xml",
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Jammu and Kashmir"),
        ),
        liveHindustan(
            "lh-chandigarh",
            "https://api.livehindustan.com/feeds/rss/chandigarh/rssfeed.xml",
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Chandigarh"),
            cities = setOf("Chandigarh"),
        ),
        liveHindustan(
            "lh-gujarat",
            "https://api.livehindustan.com/feeds/rss/gujarat/rssfeed.xml",
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
        ),
        liveHindustanCity("lh-ghazipur", "uttar-pradesh/ghazipur", "Ghazipur"),
        liveHindustanCity("lh-jaunpur", "uttar-pradesh/jaunpur", "Jaunpur"),
        liveHindustanCity("lh-mau", "uttar-pradesh/mau", "Mau"),
        liveHindustanCity("lh-mirzapur", "uttar-pradesh/mirzapur", "Mirzapur"),
        liveHindustanCity("lh-sonbhadra", "uttar-pradesh/sonbhadra", "Sonbhadra"),
    )

    private val hindiSections = listOf(
        abp("abp-sports", "https://www.abplive.com/sports/feed", NewsCategory.Sports, RssTier.Section),
        abp(
            "abp-bollywood",
            "https://www.abplive.com/entertainment/bollywood/feed",
            NewsCategory.Bollywood,
            RssTier.Section,
        ),
        abp("abp-business", "https://www.abplive.com/business/feed", NewsCategory.Business, RssTier.Section),
        abp("abp-jobs", "https://www.abplive.com/education/jobs/feed", NewsCategory.Jobs, RssTier.Section),
        abp("abp-agri", "https://www.abplive.com/agriculture/feed", NewsCategory.Agriculture, RssTier.Section),
        liveHindustan(
            "lh-entertainment",
            "https://api.livehindustan.com/feeds/rss/entertainment/rssfeed.xml",
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        liveHindustan(
            "lh-international",
            "https://api.livehindustan.com/feeds/rss/international/rssfeed.xml",
            NewsCategory.WorldNews,
            RssTier.Section,
        ),
        ddNews("dd-sports", "https://ddnews.gov.in/category/sports/feed/", NewsCategory.Sports, RssTier.Section),
    )

    private val teluguNational = listOf(
        source(
            "tv9-te-home",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "ntv-te-home",
            "NTV Telugu",
            "https://www.ntvtelugu.com/",
            "https://www.ntvtelugu.com/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "abp-te-home",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/home/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "sakshi-te",
            "Sakshi",
            "https://www.sakshi.com/",
            "https://www.sakshi.com/rss.xml",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-te",
            "Oneindia Telugu",
            "https://telugu.oneindia.com/",
            "https://telugu.oneindia.com/rss/telugu-news-fb.xml",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        pibPhoto("pib-te-photo", AppLanguage.Telugu, lang = 16, reg = 5),
    )

    private val teluguLocal = listOf(
        source(
            "abp-te-ap",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/news/andhra-pradesh/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Andhra Pradesh"),
        ),
        source(
            "abp-te-ts",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/news/telangana/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Telangana"),
        ),
        source(
            "tv9-te-ap",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/andhra-pradesh/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Andhra Pradesh"),
        ),
        source(
            "tv9-te-ts",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/telangana/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Telangana"),
        ),
        source(
            "tv9-te-hyd",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/hyderabad/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Telangana"),
            cities = setOf("Hyderabad"),
        ),
        source(
            "tv9-te-vizag",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/visakhapatnam/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Andhra Pradesh"),
            cities = setOf("Visakhapatnam"),
        ),
        source(
            "ntv-te-ap",
            "NTV Telugu",
            "https://www.ntvtelugu.com/",
            "https://www.ntvtelugu.com/andhra-pradesh/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Andhra Pradesh"),
        ),
        source(
            "ntv-te-ts",
            "NTV Telugu",
            "https://www.ntvtelugu.com/",
            "https://www.ntvtelugu.com/telangana/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Telangana"),
        ),
    )

    private val teluguSections = listOf(
        source(
            "abp-te-sports",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/sports/feed",
            AppLanguage.Telugu,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-te-cinema",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/entertainment/feed",
            AppLanguage.Telugu,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "abp-te-jobs",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/education/feed",
            AppLanguage.Telugu,
            NewsCategory.Jobs,
            RssTier.Section,
        ),
        source(
            "abp-te-agri",
            "ABP Telugu",
            "https://telugu.abplive.com/",
            "https://telugu.abplive.com/agriculture/feed",
            AppLanguage.Telugu,
            NewsCategory.Agriculture,
            RssTier.Section,
        ),
        source(
            "tv9-te-sports",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/sports/feed",
            AppLanguage.Telugu,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "tv9-te-cinema",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/entertainment/feed",
            AppLanguage.Telugu,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "tv9-te-india",
            "TV9 Telugu",
            "https://www.tv9telugu.com/",
            "https://www.tv9telugu.com/national/feed",
            AppLanguage.Telugu,
            NewsCategory.DistrictNews,
            RssTier.Section,
        ),
        source(
            "ntv-te-sports",
            "NTV Telugu",
            "https://www.ntvtelugu.com/",
            "https://www.ntvtelugu.com/sports/feed",
            AppLanguage.Telugu,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "ntv-te-cinema",
            "NTV Telugu",
            "https://www.ntvtelugu.com/",
            "https://www.ntvtelugu.com/entertainment/feed",
            AppLanguage.Telugu,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val marathiNational = listOf(
        source(
            "tv9-mr-home",
            "TV9 Marathi",
            "https://www.tv9marathi.com/",
            "https://www.tv9marathi.com/feed",
            AppLanguage.Marathi,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-mr",
            "Oneindia Marathi",
            "https://www.marathi.oneindia.com/",
            "https://marathi.oneindia.com/rss/marathi-news-fb.xml",
            AppLanguage.Marathi,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val marathiLocal = listOf(
        abpMarathiCity("abp-mr-mh", "https://marathi.abplive.com/news/maharashtra/feed", "Maharashtra"),
        abpMarathiCity(
            "abp-mr-mumbai",
            "https://marathi.abplive.com/news/mumbai/feed",
            "Maharashtra",
            "Mumbai",
        ),
        abpMarathiCity("abp-mr-pune", "https://marathi.abplive.com/news/pune/feed", "Maharashtra", "Pune"),
        abpMarathiCity("abp-mr-nagpur", "https://marathi.abplive.com/news/nagpur/feed", "Maharashtra", "Nagpur"),
        abpMarathiCity("abp-mr-nashik", "https://marathi.abplive.com/news/nashik/feed", "Maharashtra", "Nashik"),
        abpMarathiCity("abp-mr-thane", "https://marathi.abplive.com/news/thane/feed", "Maharashtra", "Thane"),
        abpMarathiCity(
            "abp-mr-aurangabad",
            "https://marathi.abplive.com/news/aurangabad/feed",
            "Maharashtra",
            "Aurangabad",
        ),
        tv9MarathiCity("tv9-mr-mumbai", "https://www.tv9marathi.com/mumbai/feed", "Mumbai"),
        tv9MarathiCity("tv9-mr-pune", "https://www.tv9marathi.com/pune/feed", "Pune"),
        tv9MarathiCity("tv9-mr-nagpur", "https://www.tv9marathi.com/nagpur/feed", "Nagpur"),
        tv9MarathiCity("tv9-mr-nashik", "https://www.tv9marathi.com/nashik/feed", "Nashik"),
        tv9MarathiCity("tv9-mr-thane", "https://www.tv9marathi.com/thane/feed", "Thane"),
        tv9MarathiCity("tv9-mr-aurangabad", "https://www.tv9marathi.com/aurangabad/feed", "Aurangabad"),
    )

    private val marathiSections = listOf(
        source(
            "abp-mr-sports",
            "ABP Majha",
            "https://marathi.abplive.com/",
            "https://marathi.abplive.com/sports/feed",
            AppLanguage.Marathi,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-mr-cinema",
            "ABP Majha",
            "https://marathi.abplive.com/",
            "https://marathi.abplive.com/entertainment/feed",
            AppLanguage.Marathi,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "abp-mr-jobs",
            "ABP Majha",
            "https://marathi.abplive.com/",
            "https://marathi.abplive.com/education/feed",
            AppLanguage.Marathi,
            NewsCategory.Jobs,
            RssTier.Section,
        ),
        source(
            "tv9-mr-sports",
            "TV9 Marathi",
            "https://www.tv9marathi.com/",
            "https://www.tv9marathi.com/sports/feed",
            AppLanguage.Marathi,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "tv9-mr-cinema",
            "TV9 Marathi",
            "https://www.tv9marathi.com/",
            "https://www.tv9marathi.com/entertainment/feed",
            AppLanguage.Marathi,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val malayalamNational = listOf(
        source(
            "mb-ml-home",
            "Mathrubhumi",
            "https://www.mathrubhumi.com/",
            "https://www.mathrubhumi.com/rss",
            AppLanguage.Malayalam,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-ml",
            "Oneindia Malayalam",
            "https://malayalam.oneindia.com/",
            "https://malayalam.oneindia.com/rss/malayalam-fb.xml",
            AppLanguage.Malayalam,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val malayalamLocal = listOf(
        source(
            "janmabhumi-ml",
            "Janmabhumi",
            "https://www.janmabhumi.in/",
            "https://www.janmabhumi.in/feed",
            AppLanguage.Malayalam,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Kerala"),
        ),
        source(
            "twentyfour-ml",
            "Twenty Four News",
            "https://www.twentyfournews.com/",
            "https://www.twentyfournews.com/feed",
            AppLanguage.Malayalam,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Kerala"),
        ),
        source(
            "suprabhaatham-ml",
            "Suprabhaatham",
            "https://www.suprabhaatham.com/",
            "https://www.suprabhaatham.com/feed",
            AppLanguage.Malayalam,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Kerala"),
        ),
    )

    private val tamilNational = listOf(
        source(
            "abp-ta-home",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/home/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "vikatan-ta",
            "Vikatan",
            "https://www.vikatan.com/",
            "https://www.vikatan.com/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-ta",
            "Oneindia Tamil",
            "https://tamil.oneindia.com/",
            "https://tamil.oneindia.com/rss/tamil-news-fb.xml",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val tamilLocal = listOf(
        source(
            "abp-ta-tn",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/news/tamil-nadu/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Tamil Nadu"),
        ),
        source(
            "abp-ta-chennai",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/news/chennai/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Tamil Nadu"),
            cities = setOf("Chennai"),
        ),
        source(
            "abp-ta-coimbatore",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/news/coimbatore/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Tamil Nadu"),
            cities = setOf("Coimbatore"),
        ),
        source(
            "abp-ta-madurai",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/news/madurai/feed",
            AppLanguage.Tamil,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Tamil Nadu"),
            cities = setOf("Madurai"),
        ),
    )

    private val tamilSections = listOf(
        source(
            "abp-ta-sports",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/sports/feed",
            AppLanguage.Tamil,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-ta-cinema",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/entertainment/feed",
            AppLanguage.Tamil,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "abp-ta-jobs",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/education/feed",
            AppLanguage.Tamil,
            NewsCategory.Jobs,
            RssTier.Section,
        ),
        source(
            "abp-ta-agri",
            "ABP Tamil",
            "https://tamil.abplive.com/",
            "https://tamil.abplive.com/agriculture/feed",
            AppLanguage.Tamil,
            NewsCategory.Agriculture,
            RssTier.Section,
        ),
    )

    private val kannadaNational = listOf(
        source(
            "tv9-kn-home",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/feed",
            AppLanguage.Kannada,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-kn",
            "Oneindia Kannada",
            "https://kannada.oneindia.com/",
            "https://kannada.oneindia.com/rss/kannada-news-fb.xml",
            AppLanguage.Kannada,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val kannadaLocal = listOf(
        source(
            "tv9-kn-ka",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/karnataka/feed",
            AppLanguage.Kannada,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Karnataka"),
        ),
        source(
            "tv9-kn-blr",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/bengaluru/feed",
            AppLanguage.Kannada,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Karnataka"),
            cities = setOf("Bengaluru"),
        ),
        source(
            "tv9-kn-mysuru",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/mysuru/feed",
            AppLanguage.Kannada,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Karnataka"),
            cities = setOf("Mysuru"),
        ),
    )

    private val kannadaSections = listOf(
        source(
            "tv9-kn-sports",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/sports/feed",
            AppLanguage.Kannada,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "tv9-kn-cinema",
            "TV9 Kannada",
            "https://www.tv9kannada.com/",
            "https://www.tv9kannada.com/entertainment/feed",
            AppLanguage.Kannada,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val bengaliNational = listOf(
        source(
            "abp-bn-home",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/home/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "tv9-bn-home",
            "TV9 Bangla",
            "https://www.tv9bangla.com/",
            "https://www.tv9bangla.com/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-bn",
            "Oneindia Bangla",
            "https://bengali.oneindia.com/",
            "https://bengali.oneindia.com/rss/bengali-news-fb.xml",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val bengaliLocal = listOf(
        source(
            "abp-bn-wb",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/news/west-bengal/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("West Bengal"),
        ),
        source(
            "abp-bn-kolkata",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/news/kolkata/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("West Bengal"),
            cities = setOf("Kolkata"),
        ),
        source(
            "tv9-bn-wb",
            "TV9 Bangla",
            "https://www.tv9bangla.com/",
            "https://www.tv9bangla.com/west-bengal/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("West Bengal"),
        ),
        source(
            "tv9-bn-kolkata",
            "TV9 Bangla",
            "https://www.tv9bangla.com/",
            "https://www.tv9bangla.com/kolkata/feed",
            AppLanguage.Bengali,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("West Bengal"),
            cities = setOf("Kolkata"),
        ),
    )

    private val bengaliSections = listOf(
        source(
            "abp-bn-sports",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/sports/feed",
            AppLanguage.Bengali,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-bn-cinema",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/entertainment/feed",
            AppLanguage.Bengali,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "abp-bn-jobs",
            "ABP Ananda",
            "https://bengali.abplive.com/",
            "https://bengali.abplive.com/education/feed",
            AppLanguage.Bengali,
            NewsCategory.Jobs,
            RssTier.Section,
        ),
        source(
            "tv9-bn-sports",
            "TV9 Bangla",
            "https://www.tv9bangla.com/",
            "https://www.tv9bangla.com/sports/feed",
            AppLanguage.Bengali,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "tv9-bn-cinema",
            "TV9 Bangla",
            "https://www.tv9bangla.com/",
            "https://www.tv9bangla.com/entertainment/feed",
            AppLanguage.Bengali,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val gujaratiNational = listOf(
        source(
            "abp-gu-home",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/home/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "tv9-gu-home",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
        source(
            "oneindia-gu",
            "Oneindia Gujarati",
            "https://gujarati.oneindia.com/",
            "https://gujarati.oneindia.com/rss/gujarati-news-fb.xml",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val gujaratiLocal = listOf(
        source(
            "abp-gu-gj",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/news/gujarat/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
        ),
        source(
            "abp-gu-ahmedabad",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/news/ahmedabad/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Ahmedabad"),
        ),
        source(
            "abp-gu-surat",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/news/surat/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Surat"),
        ),
        source(
            "abp-gu-vadodara",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/news/vadodara/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Vadodara"),
        ),
        source(
            "abp-gu-rajkot",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/news/rajkot/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Rajkot"),
        ),
        source(
            "tv9-gu-gj",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/gujarat/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
        ),
        source(
            "tv9-gu-surat",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/surat/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Surat"),
        ),
        source(
            "tv9-gu-vadodara",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/vadodara/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Vadodara"),
        ),
        source(
            "tv9-gu-rajkot",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/rajkot/feed",
            AppLanguage.Gujarati,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Gujarat"),
            cities = setOf("Rajkot"),
        ),
    )

    private val gujaratiSections = listOf(
        source(
            "abp-gu-sports",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/sports/feed",
            AppLanguage.Gujarati,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-gu-cinema",
            "ABP Asmita",
            "https://gujarati.abplive.com/",
            "https://gujarati.abplive.com/entertainment/feed",
            AppLanguage.Gujarati,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
        source(
            "tv9-gu-sports",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/sports/feed",
            AppLanguage.Gujarati,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "tv9-gu-cinema",
            "TV9 Gujarati",
            "https://www.tv9gujarati.com/",
            "https://www.tv9gujarati.com/entertainment/feed",
            AppLanguage.Gujarati,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val punjabiNational = listOf(
        source(
            "abp-pa-home",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/home/feed",
            AppLanguage.Punjabi,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val punjabiLocal = listOf(
        source(
            "abp-pa-pb",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/news/punjab/feed",
            AppLanguage.Punjabi,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Punjab"),
        ),
        source(
            "abp-pa-amritsar",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/news/amritsar/feed",
            AppLanguage.Punjabi,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Punjab"),
            cities = setOf("Amritsar"),
        ),
        source(
            "abp-pa-ludhiana",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/news/ludhiana/feed",
            AppLanguage.Punjabi,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Punjab"),
            cities = setOf("Ludhiana"),
        ),
        source(
            "abp-pa-chandigarh",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/news/chandigarh/feed",
            AppLanguage.Punjabi,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Chandigarh", "Punjab"),
            cities = setOf("Chandigarh"),
        ),
    )

    private val punjabiSections = listOf(
        source(
            "abp-pa-sports",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/sports/feed",
            AppLanguage.Punjabi,
            NewsCategory.Sports,
            RssTier.Section,
        ),
        source(
            "abp-pa-cinema",
            "ABP Sanjha",
            "https://punjabi.abplive.com/",
            "https://punjabi.abplive.com/entertainment/feed",
            AppLanguage.Punjabi,
            NewsCategory.Entertainment,
            RssTier.Section,
        ),
    )

    private val odiaNational = listOf(
        source(
            "oneindia-or",
            "Oneindia Odia",
            "https://odia.oneindia.com/",
            "https://odia.oneindia.com/rss/odia-news-fb.xml",
            AppLanguage.Odia,
            NewsCategory.DistrictNews,
            RssTier.National,
        ),
    )

    private val odiaLocal = listOf(
        source(
            "orissapost-or-odisha",
            "Orissa Post",
            "https://www.orissapost.com/",
            "https://www.orissapost.com/feed",
            AppLanguage.Odia,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Odisha"),
            cities = setOf("Bhubaneswar", "Cuttack"),
        ),
    )

    private val odiaSections = emptyList<VernacularRssSource>()

    private val assameseNational = listOf(
        source(
            "time8-as",
            "TIME8",
            "https://www.time8.in/",
            "https://www.time8.in/feed",
            AppLanguage.Assamese,
            NewsCategory.DistrictNews,
            RssTier.National,
            states = setOf("Assam"),
        ),
        source(
            "pratidin-as",
            "Asomiya Pratidin",
            "https://www.asomiyapratidin.in/",
            "https://www.asomiyapratidin.in/rss",
            AppLanguage.Assamese,
            NewsCategory.DistrictNews,
            RssTier.National,
            states = setOf("Assam"),
        ),
        source(
            "time8-as-india",
            "TIME8 India",
            "https://www.time8.in/",
            "https://www.time8.in/category/india/feed",
            AppLanguage.Assamese,
            NewsCategory.DistrictNews,
            RssTier.National,
            states = setOf("Assam"),
        ),
        source(
            "time8-as-world",
            "TIME8 World",
            "https://www.time8.in/",
            "https://www.time8.in/category/world/feed",
            AppLanguage.Assamese,
            NewsCategory.WorldNews,
            RssTier.National,
            states = setOf("Assam"),
        ),
        source(
            "time8-as-politics",
            "TIME8 Politics",
            "https://www.time8.in/",
            "https://www.time8.in/category/politics/feed",
            AppLanguage.Assamese,
            NewsCategory.GovernmentPolicies,
            RssTier.National,
            states = setOf("Assam"),
        ),
    )

    private val assameseLocal = listOf(
        source(
            "time8-as-guwahati",
            "TIME8 Guwahati",
            "https://www.time8.in/",
            "https://www.time8.in/category/guwahati/feed",
            AppLanguage.Assamese,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Assam"),
            cities = setOf("Guwahati"),
        ),
        source(
            "time8-as-assam",
            "TIME8 Assam",
            "https://www.time8.in/",
            "https://www.time8.in/category/assam/feed",
            AppLanguage.Assamese,
            NewsCategory.DistrictNews,
            RssTier.Local,
            states = setOf("Assam"),
            cities = setOf("Guwahati", "Dibrugarh", "Jorhat", "Silchar"),
        ),
    )

    private val assameseSections = listOf(
        source(
            "time8-as-education",
            "TIME8 Education",
            "https://www.time8.in/",
            "https://www.time8.in/category/education/feed",
            AppLanguage.Assamese,
            NewsCategory.Education,
            RssTier.Section,
            states = setOf("Assam"),
        ),
    )

    private val urduNational = listOf(
        source(
            "siasat-ur",
            "Siasat Urdu",
            "https://urdu.siasat.com/",
            "https://urdu.siasat.com/feed",
            AppLanguage.Urdu,
            NewsCategory.DistrictNews,
            RssTier.National,
            states = setOf("Telangana", "Delhi"),
        ),
        source(
            "qaumi-ur",
            "Qaumi Awaz",
            "https://www.qaumiawaz.com/",
            "https://www.qaumiawaz.com/feed",
            AppLanguage.Urdu,
            NewsCategory.DistrictNews,
            RssTier.National,
            states = setOf("Delhi", "Uttar Pradesh"),
        ),
    )

    private fun source(
        id: String,
        publisher: String,
        home: String,
        rss: String,
        language: AppLanguage,
        category: NewsCategory,
        tier: RssTier,
        states: Set<String> = emptySet(),
        cities: Set<String> = emptySet(),
        allowWithoutImage: Boolean = false,
        isPhotoFeed: Boolean = false,
    ) = VernacularRssSource(
        publisherId = id,
        publisherName = publisher,
        homeUrl = home,
        rssUrl = rss,
        language = language,
        category = category,
        states = states,
        cities = cities,
        allowWithoutImage = allowWithoutImage,
        isPhotoFeed = isPhotoFeed,
        tier = tier,
    )

    private fun abp(
        id: String,
        rss: String,
        category: NewsCategory,
        tier: RssTier,
        states: Set<String> = emptySet(),
        cities: Set<String> = emptySet(),
    ) = source(
        id = id,
        publisher = "ABP Live",
        home = "https://www.abplive.com/",
        rss = rss,
        language = AppLanguage.Hindi,
        category = category,
        tier = tier,
        states = states,
        cities = cities,
    )

    private fun abpState(id: String, rss: String, vararg states: String) = abp(
        id = id,
        rss = rss,
        category = NewsCategory.DistrictNews,
        tier = RssTier.Local,
        states = states.toSet(),
    )

    private fun abpMarathiCity(id: String, rss: String, state: String, city: String? = null) = source(
        id = id,
        publisher = "ABP Majha",
        home = "https://marathi.abplive.com/",
        rss = rss,
        language = AppLanguage.Marathi,
        category = NewsCategory.DistrictNews,
        tier = RssTier.Local,
        states = setOf(state),
        cities = city?.let { setOf(it) }.orEmpty(),
    )

    private fun tv9MarathiCity(id: String, rss: String, city: String) = source(
        id = id,
        publisher = "TV9 Marathi",
        home = "https://www.tv9marathi.com/",
        rss = rss,
        language = AppLanguage.Marathi,
        category = NewsCategory.DistrictNews,
        tier = RssTier.Local,
        states = setOf("Maharashtra"),
        cities = setOf(city),
    )

    private fun liveHindustan(
        id: String,
        rss: String,
        category: NewsCategory,
        tier: RssTier,
        states: Set<String> = emptySet(),
        cities: Set<String> = emptySet(),
    ) = source(
        id = id,
        publisher = "Live Hindustan",
        home = "https://www.livehindustan.com/",
        rss = rss,
        language = AppLanguage.Hindi,
        category = category,
        tier = tier,
        states = states,
        cities = cities,
    )

    private fun liveHindustanCity(id: String, path: String, city: String) = liveHindustan(
        id = id,
        rss = "https://api.livehindustan.com/feeds/rss/$path/rssfeed.xml",
        category = NewsCategory.DistrictNews,
        tier = RssTier.Local,
        states = emptySet(),
        cities = setOf(city),
    )

    private fun ddNews(id: String, rss: String, category: NewsCategory, tier: RssTier) = source(
        id = id,
        publisher = "DD News",
        home = "https://ddnews.gov.in/",
        rss = rss,
        language = AppLanguage.Hindi,
        category = category,
        tier = tier,
        allowWithoutImage = true,
    )

    private fun pib(
        id: String,
        language: AppLanguage,
        lang: Int,
        reg: Int,
        category: NewsCategory,
        states: Set<String> = emptySet(),
    ) = source(
        id = id,
        publisher = "Press Information Bureau",
        home = "https://pib.gov.in/",
        rss = "https://pib.gov.in/RssMain.aspx?ModId=6&Lang=$lang&Regid=$reg",
        language = language,
        category = category,
        tier = RssTier.National,
        states = states,
        allowWithoutImage = true,
    )

    private fun pibPhoto(
        id: String,
        language: AppLanguage,
        lang: Int,
        reg: Int,
        states: Set<String> = emptySet(),
    ) = source(
        id = id,
        publisher = "Press Information Bureau",
        home = "https://pib.gov.in/",
        rss = "https://pib.gov.in/RssMain.aspx?ModId=8&Lang=$lang&Regid=$reg",
        language = language,
        category = NewsCategory.DistrictNews,
        tier = RssTier.National,
        states = states,
        allowWithoutImage = true,
        isPhotoFeed = true,
    )
}
