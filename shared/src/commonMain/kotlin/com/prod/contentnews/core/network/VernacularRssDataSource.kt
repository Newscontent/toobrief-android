package com.prod.contentnews.core.network

import com.prod.contentnews.core.feed.resolvedAgainst
import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.GeoScope
import com.prod.contentnews.core.model.IndiaCityCatalog
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.NewsRegion
import com.prod.contentnews.core.model.Publisher
import com.prod.contentnews.core.model.TrustSignal
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.util.hasPreferredScript
import com.prod.contentnews.util.isHttpUrl
import com.prod.contentnews.util.isPlaceholderOrGenericImageUrl
import com.prod.contentnews.util.looksLikeEnglishContent
import com.prod.contentnews.util.matchesPreferredLanguage
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.isSuccess
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

internal class VernacularRssDataSource(
    private val httpClient: HttpClient,
) {
    suspend fun load(preferences: UserNewsPreferences, limit: Int = 48): List<Article> {
        if (preferences.language.usesLatinTypography) return emptyList()
        return loadFeeds(
            feeds = VernacularRssCatalog.feedsFor(
                preferences.language,
                preferences.city,
                preferences.state,
            ),
            preferences = preferences,
            limit = limit,
            requirePreferredScript = true,
            requirePreferredLanguage = true,
        )
    }

    /**
     * English + India: pull place-matched local RSS plus national/section Indic feeds
     * so For You is not tech-only when the API mix is thin. City/state optional —
     * without them, national + section feeds still load for the place language.
     */
    suspend fun loadIndiaLocalForEnglish(
        preferences: UserNewsPreferences,
        limit: Int = 56,
    ): List<Article> {
        if (!preferences.language.usesLatinTypography) return emptyList()
        if (preferences.region != NewsRegion.India) return emptyList()
        val city = preferences.city?.trim().orEmpty()
        val state = preferences.state?.trim().orEmpty()
        val indic = VernacularRssCatalog.indicLanguageForPlace(
            city.takeIf { it.isNotBlank() },
            state.takeIf { it.isNotBlank() },
        )
        return loadFeeds(
            feeds = VernacularRssCatalog.feedsFor(
                language = indic,
                city = city.takeIf { it.isNotBlank() },
                state = state.takeIf { it.isNotBlank() },
            ),
            preferences = preferences,
            limit = limit,
            requirePreferredScript = false,
            requirePreferredLanguage = false,
        ).filter { article ->
            // English session must never surface Hindi/Indic script cards.
            looksLikeEnglishContent(article.headline, article.summary)
        }
    }

    suspend fun loadEnglishTech(preferences: UserNewsPreferences, limit: Int = 24): List<Article> {
        if (!preferences.language.usesLatinTypography) return emptyList()
        return loadFeeds(
            feeds = EnglishTechRssCatalog.feedsForLoad(),
            preferences = preferences,
            limit = limit,
            requirePreferredScript = false,
            requirePreferredLanguage = true,
        ).filter { article ->
            looksLikeEnglishContent(article.headline, article.summary)
        }
    }

    suspend fun loadMixedVideos(preferences: UserNewsPreferences, limit: Int = 24): List<Article> {
        val feeds = if (preferences.language.usesLatinTypography) {
            VideoRssCatalog.feedsForLoad()
        } else {
            VideoRssCatalog.hindiFeedsForLoad()
        }
        return loadFeeds(
            feeds = feeds,
            preferences = preferences,
            limit = limit,
            requirePreferredScript = false,
            requirePreferredLanguage = false,
        ).filter { article ->
            article.mediaType == "video" && !article.videoUrl.isNullOrBlank()
        }.let { clips ->
            if (preferences.language.usesLatinTypography) {
                clips.filter { article ->
                    looksLikeEnglishContent(article.headline, article.summary)
                }
            } else {
                clips
            }
        }
    }

    private suspend fun loadFeeds(
        feeds: List<VernacularRssSource>,
        preferences: UserNewsPreferences,
        limit: Int,
        requirePreferredScript: Boolean,
        requirePreferredLanguage: Boolean,
    ): List<Article> {
        if (feeds.isEmpty()) return emptyList()
        val fetched = coroutineScope {
            feeds.map { source ->
                async { source to fetchItems(source.rssUrl) }
            }.awaitAll()
        }
        return fetched
            .flatMap { (source, items) ->
                items.mapNotNull { item ->
                    item.toArticle(source = source)?.resolvedAgainst(
                        preferences = preferences,
                        sourceTier = source.tier,
                        sourceCities = source.cities,
                        sourceStates = source.states,
                    )
                }
            }
            .filter { article ->
                (!requirePreferredLanguage || article.matchesPreferredLanguage(preferences.language)) &&
                    (!requirePreferredScript || article.hasPreferredScript(preferences.language))
            }
            .distinctBy { article -> article.originalUrl.lowercase() }
            .sortedWith(
                compareByDescending<Article> { article -> localScore(article, preferences) }
                    .thenByDescending { article -> article.publishedAtEpochMillis },
            )
            .take(limit)
    }

    private suspend fun fetchItems(url: String): List<RssItem> =
        withTimeoutOrNull(12_000) {
            runCatching {
                val response = httpClient.get(url) {
                    header(HttpHeaders.UserAgent, EYE_NEWZ_BOT_USER_AGENT)
                    header(HttpHeaders.Accept, "application/rss+xml, application/xml, text/xml, */*")
                }
                if (!response.status.isSuccess()) return@runCatching emptyList()
                parseRssItems(response.bodyAsText())
            }.getOrDefault(emptyList())
        } ?: emptyList()
}

private fun localScore(article: Article, preferences: UserNewsPreferences): Int {
    val city = preferences.city?.trim().orEmpty()
    val state = preferences.state?.trim().orEmpty().ifBlank {
        IndiaCityCatalog.cities
            .firstOrNull { it.name.equals(city, ignoreCase = true) }
            ?.state
            .orEmpty()
    }
    if (city.isBlank() && state.isBlank()) return 0
    val haystack = "${article.headline} ${article.summary}"
    var score = 0
    if (city.isNotBlank() && containsIgnoreCase(haystack, city)) score += 8
    if (city.isNotBlank()) {
        CITY_NATIVE_HINTS[city]?.forEach { hint ->
            if (haystack.contains(hint)) score += 8
        }
    }
    if (state.isNotBlank() && containsIgnoreCase(haystack, state)) score += 4
    return score
}

private fun containsIgnoreCase(haystack: String, needle: String): Boolean {
    if (needle.isBlank()) return false
    return haystack.contains(needle, ignoreCase = true)
}

private fun RssItem.toArticle(
    source: VernacularRssSource,
): Article? {
    val image = imageUrl?.takeIf { url -> isHttpUrl(url) && !isPlaceholderOrGenericImageUrl(url) }
    if (image == null && !source.allowWithoutImage) return null
    val teaserRaw = description.trim().ifBlank { title.trim() }
    // One-line RSS teasers feel broken next to ~65-word briefs — skip thin leftovers.
    // Video/photo feeds often ship short captions; keep those.
    // Title+image cards with a short teaser are still useful in Trending.
    if (!source.isVideoFeed && !source.isPhotoFeed &&
        countRssWords(teaserRaw) < RSS_BRIEF_MIN_WORDS
    ) {
        val combined = countRssWords("$title $teaserRaw")
        if (image == null || combined < 6) return null
    }
    val teaser = teaserRaw.ifBlank { title.trim() }
    val rightsDetail = if (teaser.isBlank()) "MetadataOnly" else "RssTeaser"
    val (publishedAt, hasReliableDate) = resolveRssPublishedAt(publishedAtEpochMillis)
    val baseTags = if (hasReliableDate) emptyList() else listOf(RSS_UNDATED_TAG)
    val ytId = youtubeVideoId
        ?: Regex("""(?:v=|youtu\.be/|embed/|shorts/)([A-Za-z0-9_-]{6,})""")
            .find(link)
            ?.groupValues
            ?.getOrNull(1)
    val headline = title.trim().ifBlank { return null }
    // Videos hub is news Shorts — skip livestreams and pure celebrity filler.
    if (source.isVideoFeed && isNonNewsVideoHeadline(headline)) return null
    val playUrl = when {
        source.isVideoFeed && !ytId.isNullOrBlank() ->
            "https://www.youtube.com/shorts/$ytId"
        source.isVideoFeed -> link
        else -> null
    }
    return Article(
        id = "rss-${source.publisherId}-${originalId(link)}",
        headline = headline,
        summary = teaser,
        originalUrl = link,
        publisher = Publisher(
            id = publisherStableId(source),
            name = source.publisherName,
            homeUrl = source.homeUrl,
        ),
        publishedAtEpochMillis = publishedAt,
        category = if (source.isPhotoFeed) NewsCategory.DistrictNews else source.category,
        readingTimeMinutes = 1,
        imageUrl = image ?: ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
        thumbnailUrl = image ?: ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
        posterUrl = image ?: ytId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
        mediaType = if (source.isVideoFeed) "video" else "image",
        videoUrl = playUrl,
        trustSignals = listOf(
            TrustSignal(label = "Source", detail = source.publisherName),
            TrustSignal(label = "Rights", detail = rightsDetail),
            TrustSignal(label = "Locale", detail = "${source.language.languageTag} / in"),
        ),
        tags = baseTags,
        contentLanguage = source.language.languageTag,
        countryCode = when {
            source.category == NewsCategory.WorldNews -> "global"
            source.language.usesLatinTypography && source.category in ENGLISH_GLOBAL_CATEGORIES ->
                "global"
            else -> "in"
        },
        geoScope = when {
            source.category == NewsCategory.WorldNews -> GeoScope.World
            source.language.usesLatinTypography && source.category in ENGLISH_GLOBAL_CATEGORIES ->
                GeoScope.World
            source.tier == RssTier.Local -> GeoScope.Local
            else -> GeoScope.National
        },
        geoState = source.states.firstOrNull(),
        geoCity = source.cities.firstOrNull(),
    )
}

private fun publisherStableId(source: VernacularRssSource): String = when {
    source.publisherName.equals("ABP Live", ignoreCase = true) -> "abp-live"
    source.publisherName.equals("ABP Telugu", ignoreCase = true) -> "abp-telugu"
    source.publisherName.equals("ABP Majha", ignoreCase = true) -> "abp-majha"
    source.publisherName.equals("Live Hindustan", ignoreCase = true) -> "live-hindustan"
    source.publisherName.equals("TV9 Telugu", ignoreCase = true) -> "tv9-telugu"
    source.publisherName.equals("TV9 Marathi", ignoreCase = true) -> "tv9-marathi"
    source.publisherName.equals("NTV Telugu", ignoreCase = true) -> "ntv-telugu"
    source.publisherName.equals("Mathrubhumi", ignoreCase = true) -> "mathrubhumi"
    source.publisherName.equals("ABP Tamil", ignoreCase = true) -> "abp-tamil"
    source.publisherName.equals("ABP Ananda", ignoreCase = true) -> "abp-ananda"
    source.publisherName.equals("ABP Asmita", ignoreCase = true) -> "abp-asmita"
    source.publisherName.equals("TV9 Kannada", ignoreCase = true) -> "tv9-kannada"
    source.publisherName.equals("TV9 Bangla", ignoreCase = true) -> "tv9-bangla"
    source.publisherName.equals("TV9 Gujarati", ignoreCase = true) -> "tv9-gujarati"
    source.publisherName.equals("Vikatan", ignoreCase = true) -> "vikatan"
    source.publisherName.equals("ABP Sanjha", ignoreCase = true) -> "abp-sanjha"
    source.publisherName.equals("Siasat Urdu", ignoreCase = true) -> "siasat-urdu"
    source.publisherName.equals("Qaumi Awaz", ignoreCase = true) -> "qaumi-awaz"
    else -> source.publisherId.substringBefore("-photo")
}

private fun originalId(link: String): String =
    link.trim().lowercase().hashCode().toUInt().toString(16)

/** English tech/world blogs stay global; India English civic RSS would map to `in`. */
private val ENGLISH_GLOBAL_CATEGORIES: Set<NewsCategory> = setOf(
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
    NewsCategory.WorldNews,
)

/** Drop livestreams, music, and celebrity filler from the Videos / Shorts mix. */
internal fun isNonNewsVideoHeadline(headline: String): Boolean {
    val h = headline.lowercase()
    // Keep "live updates" / breaking news; drop pure livestream / concert packaging.
    if (
        Regex(
            """\blivestream\b|\bfull\s+match\b|\bpodcast\b|\bconcert\b|\bworld\s+tour\b""" +
                """|\bmusic\s+video\b|\bofficial\s+video\b|\blyric\b|\bcover\s+song\b""" +
                """|\bwatch\s+live\s+stream\b""",
        ).containsMatchIn(h)
    ) {
        return true
    }
    return Regex(
        """#bollywood|\bbollywood\b|\bairport\s+(look|fashion)\b|\bred\s+carpet\b""" +
            """|\bneha\s+kakkar\b|\bfatima\s+sana\b|\bcelebrity\b|\bviral\s+dance\b""" +
            """|\bed\s+sheeran\b|\btaylor\s+swift\b|\bjustin\s+bieber\b|\bkpop\b""" +
            """|\btrailer\b|\bteaser\b|\bsinging\b|\bguitar\b|\bstandup\b""" +
            """|\bcomedy\s+sketch\b|\bprank\b|\bgaming\b|\bminecraft\b|\bfortnite\b""" +
            """|\blove\s+yourself\b|\bofficial\s+mv\b""",
    ).containsMatchIn(h)
}

/** True when a video clip is acceptable for the Videos / news-Shorts hub. */
internal fun isNewsShortsEligible(article: com.prod.contentnews.core.model.Article): Boolean {
    if (article.mediaType != "video" || article.videoUrl.isNullOrBlank()) return false
    val entertainment = setOf(
        NewsCategory.Entertainment,
        NewsCategory.Bollywood,
        NewsCategory.Gaming,
    )
    if (article.category in entertainment) return false
    if (isNonNewsVideoHeadline(article.headline)) return false
    val publisher = article.publisher.name.lowercase()
    // Old viral VideoRssCatalog used fake publisher labels Sports / Entertainment / Tech.
    if (publisher in setOf("sports", "entertainment", "tech", "viral", "mkbhd")) {
        return false
    }
    if (article.id.startsWith("rss-yt-sports-") ||
        article.id.startsWith("rss-yt-ent-") ||
        article.id.startsWith("rss-yt-tech-")
    ) {
        return false
    }
    // Drop obvious music / creator channels that slip in via API miscategorization.
    if (
        Regex(
            """ed sheeran|vevo|official artist|spotify|record label|""" +
                """pewdiepie|mrbeast|t-series|sony music|warner music""",
        ).containsMatchIn(publisher)
    ) {
        return false
    }
    return true
}

private val CITY_NATIVE_HINTS = mapOf(
    "Delhi" to listOf("दिल्ली", "NCR"),
    "Mumbai" to listOf("मुंबई"),
    "Pune" to listOf("पुणे"),
    "Nagpur" to listOf("नागपूर", "नागपुर"),
    "Nashik" to listOf("नाशिक"),
    "Thane" to listOf("ठाणे"),
    "Aurangabad" to listOf("औरंगाबाद", "छत्रपती संभाजीनगर"),
    "Hyderabad" to listOf("हैदराबाद", "హైదరాబాద్", "حیدرآباد"),
    "Warangal" to listOf("వరంగల్", "वारंगल"),
    "Vijayawada" to listOf("విజయవాడ"),
    "Visakhapatnam" to listOf("విశాఖపట్నం", "Vizag"),
    "Guntur" to listOf("గుంటూరు"),
    "Tirupati" to listOf("తిరుపతి"),
    "Lucknow" to listOf("लखनऊ", "لکھنؤ"),
    "Jaipur" to listOf("जयपुर"),
    "Bhopal" to listOf("भोपाल"),
    "Patna" to listOf("पटना"),
    "Kochi" to listOf("कोच्चि", "കൊച്ചി", "എറണാകുളം", "Ernakulam"),
    "Thiruvananthapuram" to listOf("तिरुवनंतपुरम", "തിരുവനന്തപുരം"),
    "Kozhikode" to listOf("കോഴിക്കോട്", "Calicut"),
    "Thrissur" to listOf("തൃശൂർ"),
    "Kannur" to listOf("കണ്ണൂർ"),
    "Chennai" to listOf("சென்னை", "चेन्नई"),
    "Coimbatore" to listOf("கோயம்புத்தூர்"),
    "Madurai" to listOf("மதுரை"),
    "Tiruchirappalli" to listOf("திருச்சி", "Tiruchi", "Trichy"),
    "Bengaluru" to listOf("ಬೆಂಗಳೂರು", "बेंगलुरु"),
    "Mysuru" to listOf("ಮೈಸೂರು"),
    "Mangaluru" to listOf("ಮಂಗಳೂರು"),
    "Hubballi" to listOf("ಹುಬ್ಬಳ್ಳಿ"),
    "Kolkata" to listOf("কলকাতা", "कोलकाता"),
    "Howrah" to listOf("হাওড়া"),
    "Asansol" to listOf("আসানসোল"),
    "Siliguri" to listOf("শিলিগুড়ি"),
    "Ahmedabad" to listOf("અમદાવાદ", "अहमदाबाद"),
    "Surat" to listOf("સુરત"),
    "Vadodara" to listOf("વડોદરા"),
    "Rajkot" to listOf("રાજકોટ"),
    "Amritsar" to listOf("ਅੰਮ੍ਰਿਤਸਰ"),
    "Ludhiana" to listOf("ਲੁਧਿਆਣਾ"),
    "Jalandhar" to listOf("ਜਲੰਧਰ"),
    "Patiala" to listOf("ਪਟਿਆਲਾ"),
    "Chandigarh" to listOf("ਚੰਡੀਗੜ੍ਹ", "चंडीगढ़"),
    "Bhubaneswar" to listOf("ଭୁବନେଶ୍ୱର"),
    "Cuttack" to listOf("କଟକ"),
    "Rourkela" to listOf("ରାଉରକେଲା"),
    "Puri" to listOf("ପୁରୀ"),
    "Guwahati" to listOf("গুৱাহাটী", "गुवाहाटी"),
    "Dibrugarh" to listOf("ডিব্ৰুগড়"),
    "Jorhat" to listOf("যোৰহাট"),
    "Silchar" to listOf("শিলচৰ"),
)
