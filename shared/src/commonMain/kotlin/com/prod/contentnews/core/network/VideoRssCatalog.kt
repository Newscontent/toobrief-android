package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.NewsCategory
import kotlinx.datetime.Clock

internal object VideoRssCatalog {
    fun feedsForLoad(nowEpochMillis: Long = Clock.System.now().toEpochMilliseconds()): List<VernacularRssSource> {
        val window = (nowEpochMillis / 900_000L).toInt().coerceAtLeast(0)
        val rotated = sources.drop(window % sources.size) + sources.take(window % sources.size)
        val viral = rotated.filter { it.category !in TECH_VIDEO_CATEGORIES }.take(6)
        val tech = rotated.filter { it.category in TECH_VIDEO_CATEGORIES }.take(2)
        return (viral + tech).distinctBy { it.rssUrl }.take(8)
    }

    private fun yt(id: String, name: String, channelId: String, category: NewsCategory): VernacularRssSource =
        VernacularRssSource(
            publisherId = id,
            publisherName = name,
            homeUrl = "https://www.youtube.com/channel/$channelId",
            rssUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId",
            language = AppLanguage.English,
            category = category,
            isVideoFeed = true,
            tier = RssTier.National,
        )

    private val sources: List<VernacularRssSource> = listOf(
        yt("yt-sports-1", "Sports", "UC0C-w0YjGpqDXGB8IHb662A", NewsCategory.Sports),
        yt("yt-sports-2", "Sports 2", "UC4R8DWoMoI7CAwX8_LjQHig", NewsCategory.Sports),
        yt("yt-ent-1", "Entertainment", "UC-lHJZR3Gqxm24_Vd_AJ5Yw", NewsCategory.Entertainment),
        yt("yt-ent-2", "Cinema", "UCYfdidRxbB8Qhf0Nx7ioOYw", NewsCategory.Entertainment),
        yt("yt-world-1", "World", "UCNye-wNBqNL5YzHFx2aH-8Q", NewsCategory.WorldNews),
        yt("yt-world-2", "World 2", "UC16niRr50-MS1ZwE_BCqYXg", NewsCategory.WorldNews),
        yt("yt-tech-1", "Tech", "UCBJycerR1HoQ5sWHrvcPv0Q", NewsCategory.Technology),
        yt("yt-tech-2", "AI", "UCsT0YIqwnpJCM-mx7-gSA4Q", NewsCategory.Technology),
    )
}
