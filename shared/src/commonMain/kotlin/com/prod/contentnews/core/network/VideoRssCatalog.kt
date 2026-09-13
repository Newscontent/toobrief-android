package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.NewsCategory

/**
 * YouTube **news Shorts** for the Videos hub (UUSH Shorts-only playlists).
 * Entertainment / music / celebrity channels are intentionally excluded.
 */
internal object VideoRssCatalog {
    fun feedsForLoad(nowEpochMillis: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): List<VernacularRssSource> {
        return rotateTake(englishPool, nowEpochMillis, take = 10)
    }

    fun hindiFeedsForLoad(nowEpochMillis: Long = kotlin.time.Clock.System.now().toEpochMilliseconds()): List<VernacularRssSource> {
        return rotateTake(hindiPool, nowEpochMillis, take = 10)
    }

    fun knownNewsPublisherNames(): Set<String> =
        (englishPool + hindiPool).map { it.publisherName.lowercase() }.toSet()

    private fun rotateTake(
        pool: List<VernacularRssSource>,
        nowEpochMillis: Long,
        take: Int,
    ): List<VernacularRssSource> {
        if (pool.isEmpty()) return emptyList()
        val window = (nowEpochMillis / 600_000L).toInt().coerceAtLeast(0)
        val rotated = pool.drop(window % pool.size) + pool.take(window % pool.size)
        return rotated.distinctBy { it.rssUrl }.take(take)
    }

    private fun ytShorts(
        id: String,
        name: String,
        channelId: String,
        category: NewsCategory,
        language: AppLanguage = AppLanguage.English,
    ): VernacularRssSource {
        require(channelId.startsWith("UC")) { "expected UC channel id: $channelId" }
        val shortsPlaylistId = "UUSH" + channelId.removePrefix("UC")
        return VernacularRssSource(
            publisherId = id,
            publisherName = name,
            homeUrl = "https://www.youtube.com/channel/$channelId",
            rssUrl = "https://www.youtube.com/feeds/videos.xml?playlist_id=$shortsPlaylistId",
            language = language,
            category = category,
            isVideoFeed = true,
            allowWithoutImage = true,
            tier = RssTier.National,
        )
    }

    private val indiaEnglish: List<VernacularRssSource> = listOf(
        ytShorts("yt-ndtv", "NDTV", "UCZFMm1mMw0F81Z37aaEzTUA", NewsCategory.DistrictNews),
        ytShorts("yt-ndtv-india", "NDTV India", "UC9CYT9gSNLevX5ey2_6CK0Q", NewsCategory.DistrictNews),
        ytShorts("yt-india-today", "India Today", "UCYPvAwZP8pZhSMW8qs7cVCw", NewsCategory.DistrictNews),
        ytShorts("yt-wion", "WION", "UC_gUM8rL-Lrg6O3adPW9K1g", NewsCategory.WorldNews),
        ytShorts("yt-times-now", "Times Now", "UC6RJ7-PaXg6TIH2BzZfTV7w", NewsCategory.DistrictNews),
        ytShorts("yt-republic", "Republic", "UCwqusr8YDwM-3mEYTDeJHzw", NewsCategory.DistrictNews),
        ytShorts("yt-firstpost", "Firstpost", "UCz8QaiQxApLq8sLNcszYyJw", NewsCategory.DistrictNews),
        ytShorts("yt-cnn-news18", "CNN-News18", "UCef1-8eOpJgud7szVPlZQAQ", NewsCategory.DistrictNews),
        ytShorts("yt-mirror-now", "Mirror Now", "UCWCEYVwSqr7Epo6sSCfUgiw", NewsCategory.DistrictNews),
        ytShorts("yt-et-now", "ET Now", "UCI_mwTKUhicNzFrhm33MzBQ", NewsCategory.Business),
        ytShorts("yt-india-tv", "India TV", "UCttspZesZIDEwwpVIgoZtWQ", NewsCategory.DistrictNews),
        ytShorts("yt-india-news", "India News", "UCcH1_Lw_VbQoxGgDJ2OW0LQ", NewsCategory.DistrictNews),
        ytShorts("yt-news24", "News24", "UCO0akufu9MOzyz3nvGIXAAw", NewsCategory.DistrictNews),
    )

    private val indiaHindi: List<VernacularRssSource> = listOf(
        ytShorts("yt-aajtak", "Aaj Tak", "UCt4t-jeY85JegMlZ-E5UWtA", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-abp-news", "ABP News", "UCRWFSbif-RFENbBrSiez1DA", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-news18-india", "News18 India", "UCPP3etACgdUWvizcES1dJ8Q", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-zee-news", "Zee News", "UCIvaYmXn910QMdemBG3v1pQ", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-tv9-bharat", "TV9 Bharatvarsh", "UCOutOIcn_oho8pyVN3Ng-Pg", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-republic-bharat", "Republic Bharat", "UC7wXt18f2iA3EDXeqAVuKng", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-times-now-navbharat", "Times Now Navbharat", "UCMk9Tdc-d1BIcAFaSppiVkw", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-dd-news", "DD News", "UCKwucPzHZ7zCUIf7If-Wo1g", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-lallantop", "The Lallantop", "UCx8Z14PpntdaxCt2hakbQLQ", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-news-nation", "News Nation", "UCsNdeLwEZf86swPD3qJJ7Dw", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-sansad-tv", "Sansad TV", "UCISgnSNwqQ2i8lhCun3KtQg", NewsCategory.GovernmentPolicies, AppLanguage.Hindi),
    )

    private val indiaRegional: List<VernacularRssSource> = listOf(
        ytShorts("yt-amar-ujala", "Amar Ujala", "UCP_wvXToU5ohFLbTAkatvsw", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-hindustan", "Hindustan", "UCCJRFl1Qjo83GG_09U-DIBA", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-patrika", "Patrika", "UCTq2djCHU2srPIeNY33hoCQ", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-nbt", "Navbharat Times", "UCl8wUKzoUVzg7U6ky1ZR8hQ", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-zee-rajasthan", "Zee Rajasthan", "UCfnvGSUXKIuaCv-9E9a2UJg", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-zee-bihar", "Zee Bihar Jharkhand", "UCZUjHLJivN0OZPC_Wj8JvkA", NewsCategory.DistrictNews, AppLanguage.Hindi),
        ytShorts("yt-zee-24-taas", "Zee 24 Taas", "UCVbsFo8aCgvIRIO9RYwsQMA", NewsCategory.DistrictNews, AppLanguage.Marathi),
        ytShorts("yt-tv9-kannada", "TV9 Kannada", "UC8dnBi4WUErqYQHZ4PfsLTg", NewsCategory.DistrictNews, AppLanguage.Kannada),
        ytShorts("yt-news18-kannada", "News18 Kannada", "UCa-vioGhe2btBcZneaPonKA", NewsCategory.DistrictNews, AppLanguage.Kannada),
        ytShorts("yt-news18-telugu", "News18 Telugu", "UC-PPlFHLfi4wcFOe6DrReCQ", NewsCategory.DistrictNews, AppLanguage.Telugu),
        ytShorts("yt-news18-tamil", "News18 Tamil Nadu", "UCat88i6_rELqI_prwvjspRA", NewsCategory.DistrictNews, AppLanguage.Tamil),
        ytShorts("yt-news18-kerala", "News18 Kerala", "UC-mMi78WJST4N5o8_i1FoXw", NewsCategory.DistrictNews, AppLanguage.Malayalam),
        ytShorts("yt-asianet", "Asianet News", "UCf8w5m0YsRa8MHQ5bwSGmbw", NewsCategory.DistrictNews, AppLanguage.Malayalam),
    )

    private val international: List<VernacularRssSource> = listOf(
        ytShorts("yt-cnn", "CNN", "UCupvZG-5ko_eiXAupbDfxWw", NewsCategory.WorldNews),
        ytShorts("yt-nbc", "NBC News", "UCeY0bbntWzzVIaj2z3QigXg", NewsCategory.WorldNews),
        ytShorts("yt-abc", "ABC News", "UCBi2mrWuNuyYy4gbM6fU18Q", NewsCategory.WorldNews),
        ytShorts("yt-cbs", "CBS News", "UC8p1vwvWtl6T73JiExfWs1g", NewsCategory.WorldNews),
        ytShorts("yt-fox", "Fox News", "UCXIJgqnII2ZOINSWNOGFThA", NewsCategory.WorldNews),
        ytShorts("yt-cnbc", "CNBC", "UCvJJ_dzjViJCoLf5uKUTwoA", NewsCategory.Business),
        ytShorts("yt-reuters", "Reuters", "UChqUTb7kYRX8-EiaN3XFrSQ", NewsCategory.WorldNews),
        ytShorts("yt-ap", "Associated Press", "UC52X5wxOL_s5yw0dQk7NtgA", NewsCategory.WorldNews),
        ytShorts("yt-nyt", "The New York Times", "UCqnbDFdCpuN8CMEg0VuEBqA", NewsCategory.WorldNews),
        ytShorts("yt-wapo", "The Washington Post", "UCHd62-u_v4DvJ8TCFtpi4GA", NewsCategory.WorldNews),
        ytShorts("yt-wsj", "The Wall Street Journal", "UCK7tptUDHh-RYDsdxO1-5QQ", NewsCategory.Business),
        ytShorts("yt-usa-today", "USA TODAY", "UCP6HGa63sBC7-KHtkme-p-g", NewsCategory.WorldNews),
        ytShorts("yt-time", "TIME", "UC8Su5vZCXWRag13H53zWVwA", NewsCategory.WorldNews),
        ytShorts("yt-forbes", "Forbes", "UCmh7afBz-uWwOSSNTqUBAhg", NewsCategory.Business),
        ytShorts("yt-nypost", "New York Post", "UCrvhNP_lWuPIP6QZzJmM-bw", NewsCategory.WorldNews),
        ytShorts("yt-bbc", "BBC News", "UC16niRr50-MSBwiO3YDb3RA", NewsCategory.WorldNews),
        ytShorts("yt-sky", "Sky News", "UCoMdktPbSTixAyNGwb-UYkQ", NewsCategory.WorldNews),
        ytShorts("yt-itv", "ITV News", "UCFQgi22Ht00CpaOQLtvZx2A", NewsCategory.WorldNews),
        ytShorts("yt-c4", "Channel 4 News", "UCTrQ7HXWRRxr7OsOtodr2_w", NewsCategory.WorldNews),
        ytShorts("yt-guardian", "The Guardian", "UCIRYBXDze5krPDzAEOxFGVA", NewsCategory.WorldNews),
        ytShorts("yt-telegraph", "The Telegraph", "UCPgLNge0xqQHWM5B5EFH9Cg", NewsCategory.WorldNews),
        ytShorts("yt-independent", "The Independent", "UCshwRhftzkiov5wKR7M_LsQ", NewsCategory.WorldNews),
        ytShorts("yt-daily-mail", "Daily Mail", "UCw3fku0sH3qA3c3pZeJwdAw", NewsCategory.WorldNews),
        ytShorts("yt-aljazeera", "Al Jazeera English", "UCNye-wNBqNL5ZzHSJj3l8Bg", NewsCategory.WorldNews),
        ytShorts("yt-dw", "DW News", "UCknLrEdhRCp1aegoMqRaCZg", NewsCategory.WorldNews),
        ytShorts("yt-france24", "France 24", "UCCCPCZNChQdGa9EkATeye4g", NewsCategory.WorldNews),
        ytShorts("yt-euronews", "Euronews", "UCSrZ3UV4jOidv8ppoVuvW9Q", NewsCategory.WorldNews),
        ytShorts("yt-cgtn", "CGTN", "UCgrNz-aDmcr2uuto8_DL2jg", NewsCategory.WorldNews),
        ytShorts("yt-trt", "TRT World", "UC7fWeaHhqgM4Ry-RMpM2YYw", NewsCategory.WorldNews),
        ytShorts("yt-cna", "CNA", "UC_Lnb8ZHqqgLbp-7hltuT9w", NewsCategory.WorldNews),
        ytShorts("yt-anadolu", "Anadolu Agency", "UCph-M7aQqpi1fW0BQwn7XUA", NewsCategory.WorldNews),
        ytShorts("yt-korea-herald", "The Korea Herald", "UC7kYzfu7mHLQ7nG6AMnTc9g", NewsCategory.WorldNews),
        ytShorts("yt-tass", "TASS", "UCEyGP84v6qbsZy9-pL6Jx2g", NewsCategory.WorldNews),
    )

    private val englishPool: List<VernacularRssSource> =
        indiaEnglish + international + listOf(
            indiaHindi.first { it.publisherId == "yt-dd-news" },
            indiaHindi.first { it.publisherId == "yt-tv9-bharat" },
        )

    private val hindiPool: List<VernacularRssSource> =
        indiaHindi + indiaRegional + listOf(
            indiaEnglish.first { it.publisherId == "yt-wion" },
            indiaEnglish.first { it.publisherId == "yt-india-today" },
        )
}
