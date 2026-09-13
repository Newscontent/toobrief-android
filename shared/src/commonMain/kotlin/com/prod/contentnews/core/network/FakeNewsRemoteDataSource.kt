package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.Article
import com.prod.contentnews.core.model.NewsCategory
import com.prod.contentnews.core.model.UserNewsPreferences
import com.prod.contentnews.util.matchesPreferredLanguage

class FakeNewsRemoteDataSource : NewsRemoteDataSource {
    override suspend fun fetchFeedPage(
        cursor: String?,
        preferences: UserNewsPreferences,
        deviceId: String,
        pageSize: Int,
        categories: String,
        contentType: String,
        skipRssOverlay: Boolean,
    ): FeedPageResult {
        val all = latestArticles(preferences, deviceId)
            .let { list ->
                if (categories.isBlank()) {
                    list
                } else {
                    val allowed = categories.split(",").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
                    list.filter { it.category.name in allowed }
                }
            }
            .let { list ->
                when (contentType) {
                    "video" -> list.filter { it.mediaType == "video" }
                    "image" -> list.filter { it.mediaType != "video" }
                    else -> list
                }
            }
        val start = cursor?.let { id -> all.indexOfFirst { it.id == id } + 1 }?.coerceAtLeast(0) ?: 0
        val page = all.drop(start).take(pageSize)
        val next = if (start + pageSize < all.size) page.lastOrNull()?.id else null
        return FeedPageResult(articles = page, nextCursor = next)
    }

    override suspend fun syncUserState(
        deviceId: String,
        preferences: UserNewsPreferences,
        firebaseIdToken: String?,
    ): UserSyncResponseDto? = UserSyncResponseDto(
        accepted = true,
        favoritePublisherIds = preferences.favoritePublisherIds.toList(),
        ratePromptCompleted = preferences.ratePromptCompleted,
        ratePromptSnoozeUntilEpochMs = preferences.ratePromptSnoozeUntilEpochMs,
        ratePromptSnoozeCount = preferences.ratePromptSnoozeCount,
        favoriteTopics = preferences.favoriteTopics.toList(),
        hiddenCategories = preferences.hiddenCategories.map { it.name },
        blockedPublisherIds = preferences.blockedPublisherIds.toList(),
        blockedKeywords = preferences.blockedKeywords.toList(),
    )

    override suspend fun deleteAccount(
        deviceId: String,
        firebaseIdToken: String?,
    ): Boolean = true

    override suspend fun latestArticles(
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val now = kotlin.time.Clock.System.now().toEpochMilliseconds()
        val mapped = sampleArticles
            .mapIndexed { index, dto ->
                dto.copy(publishedAtEpochMillis = now - index * ONE_HOUR_MILLIS)
                    .asExternalModel()
            }
            .sortedByDescending { article -> article.publishedAtEpochMillis }
        return if (preferences.language.usesLatinTypography) {
            mapped.filter { article ->
                article.contentLanguage.equals("en", ignoreCase = true)
            }.ifEmpty { mapped }
        } else {
            mapped.filter { article ->
                article.matchesPreferredLanguage(preferences.language)
            }
        }
    }

    override suspend fun searchArticles(
        query: String,
        preferences: UserNewsPreferences,
        deviceId: String,
    ): List<Article> {
        val needle = query.trim().lowercase()
        if (needle.isBlank()) return emptyList()
        return latestArticles(preferences, deviceId).filter { article ->
            val haystack =
                "${article.headline} ${article.summary} ${article.category.displayName} ${article.publisher.name}"
                    .lowercase()
            haystack.contains(needle)
        }
    }

    override suspend fun fetchArticle(articleId: String): Article? =
        latestArticles().firstOrNull { it.id == articleId }
}

private const val ONE_HOUR_MILLIS = 60L * 60L * 1_000L

private val sampleArticles = listOf(
    BackendArticleDto(
        id = "android-ai-privacy-sandbox",
        headline = "Android expands privacy tooling for AI-powered apps",
        summary = "Google published updated Android guidance for developers building AI features that handle user data. The guidance emphasizes on-device processing, scoped permissions, clear disclosure, and reduced data retention for apps using personalization or summarization. Teams are advised to document data flows, limit collection to what is necessary, and provide users with understandable controls before enabling model-driven features in production apps.",
        originalUrl = "https://android-developers.googleblog.com/",
        publisherId = "android-developers",
        publisherName = "Android Developers Blog",
        publisherHomeUrl = "https://android-developers.googleblog.com/",
        publishedAtEpochMillis = 1_798_480_000_000,
        category = NewsCategory.Android.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/android-privacy/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "openai-enterprise-controls",
        headline = "OpenAI adds new enterprise controls for model usage",
        summary = "OpenAI announced administration controls aimed at companies deploying AI tools across teams. The update focuses on access policies, usage visibility, and governance features intended to help organizations manage sensitive workflows. Administrators can review activity, restrict model access by role, and apply safeguards before employees use generative tools with confidential documents, customer data, or regulated information in daily operations.",
        originalUrl = "https://openai.com/news/",
        publisherId = "openai",
        publisherName = "OpenAI News",
        publisherHomeUrl = "https://openai.com/",
        publishedAtEpochMillis = 1_798_430_000_000,
        category = NewsCategory.OpenAI.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/openai-enterprise/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "github-security-release",
        headline = "GitHub details security improvements for open source maintainers",
        summary = "GitHub outlined updates for maintainers focused on dependency review, secret scanning, and repository-level security alerts. The changes are intended to reduce time spent triaging common supply-chain risks. Maintainers can receive clearer alerts when vulnerable packages appear in pull requests, when credentials are exposed, or when protected branches need updated policies before code reaches users in production environments.",
        originalUrl = "https://github.blog/",
        publisherId = "github-blog",
        publisherName = "GitHub Blog",
        publisherHomeUrl = "https://github.blog/",
        publishedAtEpochMillis = 1_798_350_000_000,
        category = NewsCategory.Cybersecurity.name,
        readingTimeMinutes = 3,
        imageUrl = "https://picsum.photos/seed/github-security/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "startup-hiring-slowdown",
        headline = "Startup hiring remains selective as teams prioritize efficiency",
        summary = "Recent startup hiring updates show continued demand for senior engineering, AI infrastructure, security, and go-to-market roles. Companies are filling fewer roles but moving faster on candidates tied directly to revenue or product velocity. Recruiters report shorter interview loops, tighter compensation bands, and stronger emphasis on candidates who can ship quickly with limited onboarding in fast-moving early-stage teams.",
        originalUrl = "https://www.ycombinator.com/blog",
        publisherId = "yc-blog",
        publisherName = "Y Combinator",
        publisherHomeUrl = "https://www.ycombinator.com/",
        publishedAtEpochMillis = 1_798_260_000_000,
        category = NewsCategory.Hiring.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/startup-hiring/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "nvidia-robotics-platform",
        headline = "NVIDIA highlights robotics development tools for industrial teams",
        summary = "NVIDIA shared updates to its robotics software stack for simulation, training, and deployment. The tooling targets companies building autonomous machines in logistics, manufacturing, and physical AI research. Engineers can test robot behavior in virtual environments, iterate on perception models faster, and move validated workflows to hardware with fewer costly field failures during early deployment cycles.",
        originalUrl = "https://blogs.nvidia.com/",
        publisherId = "nvidia-blog",
        publisherName = "NVIDIA Blog",
        publisherHomeUrl = "https://blogs.nvidia.com/",
        publishedAtEpochMillis = 1_798_170_000_000,
        category = NewsCategory.Robotics.name,
        readingTimeMinutes = 3,
        imageUrl = "https://picsum.photos/seed/nvidia-robotics/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "sports-cricket-world-cup",
        headline = "Cricket teams prepare fresh strategies ahead of a packed tournament season",
        summary = "Coaches are balancing player workload, aggressive batting plans, and data-backed bowling matchups as major cricket fixtures approach. Analysts say teams that rotate players smartly and adapt quickly to venue conditions can gain an edge across formats, especially when travel schedules and injuries start testing squad depth.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib-sport",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_120_000_000,
        category = NewsCategory.Sports.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/cricket-season/1200/800",
        license = ContentLicense.RssTeaser,
        region = "in",
    ),
    BackendArticleDto(
        id = "bollywood-box-office",
        headline = "Bollywood releases chase strong weekend openings with regional promotions",
        summary = "Studios are leaning on city tours, short-form video campaigns, and regional-language promotions to build early momentum for new film releases. Trade watchers say audience response outside metros is becoming more important, with family audiences and smaller towns often deciding whether a movie sustains beyond opening weekend.",
        originalUrl = "https://news.abplive.com/entertainment",
        publisherId = "abp-live",
        publisherName = "ABP Live",
        publisherHomeUrl = "https://news.abplive.com/",
        publishedAtEpochMillis = 1_798_110_000_000,
        category = NewsCategory.Bollywood.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/bollywood-box-office/1200/800",
        license = ContentLicense.RssTeaser,
        region = "in",
    ),
    BackendArticleDto(
        id = "layoffs-tech-restructuring",
        headline = "Tech firms keep restructuring teams as AI spending reshapes budgets",
        summary = "Several technology companies are reviewing team structures while shifting more money toward AI infrastructure and automation products. Career advisors say workers should track roles tied to revenue, security, cloud reliability, and applied AI, as hiring remains active in focused areas even while broader teams face slower growth.",
        originalUrl = "https://techcrunch.com/category/layoffs/",
        publisherId = "techcrunch-layoffs",
        publisherName = "TechCrunch Layoffs",
        publisherHomeUrl = "https://techcrunch.com/category/layoffs/",
        publishedAtEpochMillis = 1_798_100_000_000,
        category = NewsCategory.Layoffs.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/tech-layoffs/1200/800",
        license = ContentLicense.MetadataOnly,
    ),
    BackendArticleDto(
        id = "agriculture-weather-mandi",
        headline = "Farmers track weather shifts and mandi prices before crop sales",
        summary = "Agriculture advisors are asking farmers to compare local mandi arrivals, short-term rainfall forecasts, and transport costs before selling produce. Even small changes in weather or nearby market supply can affect daily prices, making timely local information valuable for growers planning harvest, storage, and sales decisions.",
        originalUrl = "https://www.downtoearth.org.in/agriculture",
        publisherId = "down-to-earth-agri",
        publisherName = "Down To Earth Agriculture",
        publisherHomeUrl = "https://www.downtoearth.org.in/agriculture",
        publishedAtEpochMillis = 1_798_090_000_000,
        category = NewsCategory.Agriculture.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/agriculture-mandi/1200/800",
        license = ContentLicense.MetadataOnly,
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-hi-sample-scheme",
        headline = "केंद्र सरकार ने नई कल्याण योजना की रूपरेखा जारी की",
        summary = "पत्र सूचना कार्यालय के अनुसार मंत्रालय ने योजना के लाभार्थियों, आवेदन प्रक्रिया और जिला स्तर पर लागू होने वाली समय-सीमा की जानकारी दी है। पूरा ब्योरा मूल विज्ञप्ति पर पढ़ें।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_080_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-hindi-scheme/1200/800",
        license = ContentLicense.RssTeaser,
        language = "hi",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-hi-sample-rail",
        headline = "रेल मंत्रालय ने नई ट्रेनों की समय-सारणी का ऐलान किया",
        summary = "नई सेवाओं से यात्रियों को प्रमुख शहरों के बीच बेहतर कनेक्टिविटी मिलेगी। आधिकारिक विवरण पत्र सूचना कार्यालय की विज्ञप्ति में उपलब्ध है।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_070_000_000,
        category = NewsCategory.DistrictNews.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-hindi-rail/1200/800",
        license = ContentLicense.RssTeaser,
        language = "hi",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-te-sample",
        headline = "కేంద్రం కొత్త సంక్షేమ పథకం వివరాలు విడుదల చేసింది",
        summary = "ప్రెస్ ఇన్ఫర్మేషన్ బ్యూరో ప్రకారం లబ్ధిదారులు, దరఖాస్తు విధానం మరియు జిల్లా స్థాయి గడువులు ప్రకటనలో ఉన్నాయి.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_060_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-telugu/1200/800",
        license = ContentLicense.RssTeaser,
        language = "te",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-mr-sample",
        headline = "केंद्र शासनाने नवी कल्याण योजना जाहीर केली",
        summary = "पत्र सूचना कार्यालयाच्या निवेदनानुसार लाभार्थी, अर्ज प्रक्रिया आणि जिल्हा स्तरावरील मुदत स्पष्ट करण्यात आली आहे.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_050_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-marathi/1200/800",
        license = ContentLicense.RssTeaser,
        language = "mr",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-ml-sample",
        headline = "കേന്ദ്രം പുതിയ ക്ഷേമ പദ്ധതി പ്രഖ്യാപിച്ചു",
        summary = "പ്രസ് ഇൻഫർമേഷൻ ബ്യൂറോയുടെ അറിയിപ്പ് പ്രകാരം അർഹരായവർ, അപേക്ഷാ രീതി, ജില്ലാതല സമയപരിധി എന്നിവ വ്യക്തമാക്കിയിട്ടുണ്ട്.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_040_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-malayalam/1200/800",
        license = ContentLicense.RssTeaser,
        language = "ml",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-ta-sample",
        headline = "மத்திய அரசு புதிய நலத்திட்டத்தை அறிவித்தது",
        summary = "பிரஸ் இன்ஃபர்மேஷன் பீரோ அறிக்கையின்படி பயனாளர்கள், விண்ணப்ப முறை மற்றும் மாவட்ட காலக்கெடு விளக்கப்பட்டுள்ளன.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_030_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-tamil/1200/800",
        license = ContentLicense.RssTeaser,
        language = "ta",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-kn-sample",
        headline = "ಕೇಂದ್ರ ಸರ್ಕಾರ ಹೊಸ ಕಲ್ಯಾಣ ಯೋಜನೆ ಘೋಷಿಸಿದೆ",
        summary = "ಪ್ರೆಸ್ ಇನ್ಫರ್ಮೇಷನ್ ಬ್ಯೂರೋ ಹೇಳಿಕೆಯ ಪ್ರಕಾರ ಫಲಾನುಭವಿಗಳು, ಅರ್ಜಿ ವಿಧಾನ ಮತ್ತು ಜಿಲ್ಲಾ ಅವಧಿ ಸ್ಪಷ್ಟಪಡಿಸಲಾಗಿದೆ.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_020_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-kannada/1200/800",
        license = ContentLicense.RssTeaser,
        language = "kn",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-bn-sample",
        headline = "কেন্দ্র নতুন কল্যাণ প্রকল্প ঘোষণা করেছে",
        summary = "প্রেস ইনফরমেশন ব্যুরোর বিজ্ঞপ্তি অনুসারে উপকৃতরা, আবেদন পদ্ধতি ও জেলা পর্যায়ের সময়সীমা স্পষ্ট করা হয়েছে।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_010_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-bengali/1200/800",
        license = ContentLicense.RssTeaser,
        language = "bn",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-gu-sample",
        headline = "કેન્દ્ર સરકારે નવી કલ્યાણ યોજના જાહેર કરી",
        summary = "પ્રેસ ઇન્ફર્મેશન બ્યુરોના નિવેદન મુજબ લાભાર્થીઓ, અરજી પ્રક્રિયા અને જિલ્લા સ્તરની સમયમર્યાદા સ્પષ્ટ કરવામાં આવી છે.",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_798_000_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-gujarati/1200/800",
        license = ContentLicense.RssTeaser,
        language = "gu",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-pa-sample",
        headline = "ਕੇਂਦਰ ਸਰਕਾਰ ਨੇ ਨਵੀਂ ਕਲਿਆਣ ਯੋਜਨਾ ਘੋਸ਼ਿਤ ਕੀਤੀ",
        summary = "ਪ੍ਰੈਸ ਇਨਫਰਮੇਸ਼ਨ ਬਿਊਰੋ ਮੁਤਾਬਕ ਲਾਭਪਾਤਰੀ, ਅਰਜ਼ੀ ਤਰੀਕਾ ਅਤੇ ਜ਼ਿਲ੍ਹਾ ਸਮਾਂ-ਸੀਮਾ ਸਾਫ਼ ਕੀਤੀ ਗਈ ਹੈ।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_797_990_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-punjabi/1200/800",
        license = ContentLicense.RssTeaser,
        language = "pa",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-or-sample",
        headline = "କେନ୍ଦ୍ର ସରକାର ନୂଆ କଲ୍ୟାଣ ଯୋଜନା ଘୋଷଣା କଲେ",
        summary = "ପ୍ରେସ୍ ଇନଫର୍ମେସନ୍ ବ୍ୟୁରୋ ଅନୁଯାୟୀ ଲାଭାର୍ଥୀ, ଆବେଦନ ପ୍ରକ୍ରିୟା ଏବଂ ଜିଲ୍ଲା ସମୟସୀମା ସ୍ପଷ୍ଟ କରାଯାଇଛି।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_797_980_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-odia/1200/800",
        license = ContentLicense.RssTeaser,
        language = "or",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-as-sample",
        headline = "কেন্দ্ৰ চৰকাৰে নতুন কল্যাণ আঁচনি ঘোষণা কৰিলে",
        summary = "প্ৰেছ ইনফৰ্মেশ্বন ব্যুৰোৰ মতে উপকৃতসকল, আবেদন পদ্ধতি আৰু জিলাৰ সময়সীমা স্পষ্ট কৰা হৈছে।",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_797_970_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-assamese/1200/800",
        license = ContentLicense.RssTeaser,
        language = "as",
        region = "in",
    ),
    BackendArticleDto(
        id = "pib-ur-sample",
        headline = "مرکزی حکومت نے نئی فلاحی اسکیم کا اعلان کیا",
        summary = "پریس انفارمیشن بیورو کے مطابق مستحقین، درخواست کا طریقہ اور ضلعی مدت واضح کر دی گئی ہے۔",
        originalUrl = "https://pib.gov.in/",
        publisherId = "pib",
        publisherName = "Press Information Bureau",
        publisherHomeUrl = "https://pib.gov.in/",
        publishedAtEpochMillis = 1_797_960_000_000,
        category = NewsCategory.GovernmentPolicies.name,
        readingTimeMinutes = 2,
        imageUrl = "https://picsum.photos/seed/pib-urdu/1200/800",
        license = ContentLicense.RssTeaser,
        language = "ur",
        region = "in",
    ),
)
