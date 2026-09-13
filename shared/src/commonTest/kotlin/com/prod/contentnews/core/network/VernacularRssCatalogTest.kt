package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.AppLanguage
import kotlin.test.Test
import kotlin.test.assertTrue

class VernacularRssCatalogTest {
    @Test
    fun launchIndicLanguagesHaveSources() {
        val languages = listOf(
            AppLanguage.Hindi,
            AppLanguage.Telugu,
            AppLanguage.Marathi,
            AppLanguage.Malayalam,
            AppLanguage.Tamil,
            AppLanguage.Kannada,
            AppLanguage.Bengali,
            AppLanguage.Gujarati,
            AppLanguage.Punjabi,
            AppLanguage.Odia,
            AppLanguage.Assamese,
            AppLanguage.Urdu,
        )
        languages.forEach { language ->
            assertTrue(
                VernacularRssCatalog.sources.any { it.language == language },
                "expected sources for $language",
            )
            assertTrue(
                VernacularRssCatalog.feedsFor(language, city = null).isNotEmpty(),
                "expected default feeds for $language",
            )
        }
    }

    @Test
    fun teluguHyderabadUsesTelanganaFeedsNotKerala() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Telugu, "Hyderabad").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("telangana") || it.contains("hyderabad") })
        assertTrue(urls.none { it.contains("kerala") || it.contains("mathrubhumi") })
        assertTrue(urls.none { it.contains("marathi") })
    }

    @Test
    fun marathiMumbaiUsesMaharashtraFeedsNotKerala() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Marathi, "Mumbai").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("mumbai") || it.contains("maharashtra") || it.contains("tv9marathi") })
        assertTrue(urls.none { it.contains("kerala") || it.contains("telugu") })
    }

    @Test
    fun malayalamKochiUsesKeralaFeedsNotTelangana() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Malayalam, "Kochi").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("mathrubhumi") || it.contains("janmabhumi") || it.contains("twentyfour") })
        assertTrue(urls.none { it.contains("telangana") || it.contains("tv9telugu") })
        assertTrue(urls.none { it.contains("tv9marathi") })
    }

    @Test
    fun teluguDefaultCityUsesTelanganaLocal() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Telugu, city = null).map { it.rssUrl }
        assertTrue(urls.any { it.contains("telangana") })
        assertTrue(urls.none { it.contains("kerala") })
    }

    @Test
    fun tamilChennaiUsesTamilNaduFeedsNotKerala() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Tamil, "Chennai").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("tamil") || it.contains("chennai") || it.contains("vikatan") })
        assertTrue(urls.none { it.contains("kerala") || it.contains("tv9kannada") })
        assertTrue(urls.none { it.contains("gujarati") })
    }

    @Test
    fun kannadaBengaluruUsesKarnatakaFeedsNotTamilNadu() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Kannada, "Bengaluru").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("tv9kannada") || it.contains("karnataka") || it.contains("bengaluru") })
        assertTrue(urls.none { it.contains("tamil.abplive") || it.contains("chennai") })
    }

    @Test
    fun bengaliKolkataUsesWestBengalFeedsNotGujarat() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Bengali, "Kolkata").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("kolkata") || it.contains("west-bengal") || it.contains("tv9bangla") || it.contains("bengali") })
        assertTrue(urls.none { it.contains("gujarati") || it.contains("tv9kannada") })
    }

    @Test
    fun gujaratiAhmedabadUsesGujaratFeedsNotBengal() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Gujarati, "Ahmedabad").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("gujarat") || it.contains("ahmedabad") || it.contains("tv9gujarati") })
        assertTrue(urls.none { it.contains("west-bengal") || it.contains("kolkata") || it.contains("tamil.abplive") })
    }

    @Test
    fun punjabiAmritsarUsesPunjabFeeds() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Punjabi, "Amritsar").map { it.rssUrl }
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("punjabi") || it.contains("amritsar") || it.contains("punjab") })
        assertTrue(urls.none { it.contains("odia") || it.contains("qaumiawaz") })
    }

    @Test
    fun odiaBhubaneswarUsesOdishaFeeds() {
        val urls = VernacularRssCatalog.feedsFor(AppLanguage.Odia, "Bhubaneswar").map { it.rssUrl }
        assertTrue(urls.isNotEmpty())
        assertTrue(urls.any { it.contains("odia") || it.contains("orissapost") })
        assertTrue(urls.none { it.contains("punjabi.abplive") })
    }

    @Test
    fun assameseAndUrduHaveFeeds() {
        assertTrue(VernacularRssCatalog.feedsFor(AppLanguage.Assamese, "Guwahati").isNotEmpty())
        assertTrue(VernacularRssCatalog.feedsFor(AppLanguage.Urdu, "Hyderabad").isNotEmpty())
        val urdu = VernacularRssCatalog.feedsFor(AppLanguage.Urdu, "Delhi").map { it.rssUrl }
        assertTrue(urdu.any { it.contains("siasat") || it.contains("qaumi") })
    }

    @Test
    fun assameseGuwahatiPrefersLocalTime8Feeds() {
        val feeds = VernacularRssCatalog.feedsFor(AppLanguage.Assamese, "Guwahati")
        val urls = feeds.map { it.rssUrl }
        assertTrue(feeds.size >= 4, "expected denser Assamese catalog, got ${feeds.size}")
        assertTrue(urls.size <= 14)
        assertTrue(urls.any { it.contains("guwahati") }, urls.toString())
        assertTrue(urls.any { it.contains("asomiyapratidin") || it.contains("time8") })
        assertTrue(urls.none { it.contains("kerala") || it.contains("tv9marathi") })
    }

    @Test
    fun assameseDefaultIncludesNationalAndEducation() {
        val sources = VernacularRssCatalog.sources.filter { it.language == AppLanguage.Assamese }
        assertTrue(sources.size >= 8, "expected expanded Assamese sources, got ${sources.size}")
        assertTrue(sources.any { it.rssUrl.contains("/education/") })
        assertTrue(sources.any { it.rssUrl.contains("/politics/") })
        val defaultFeeds = VernacularRssCatalog.feedsFor(AppLanguage.Assamese, city = null)
        assertTrue(defaultFeeds.isNotEmpty())
    }
}
