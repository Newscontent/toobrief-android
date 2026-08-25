package com.prod.contentnews.core.network

import com.prod.contentnews.core.model.AppLanguage
import com.prod.contentnews.core.model.NewsCategory
import kotlinx.datetime.Clock

internal object EnglishTechRssCatalog {
    val sources: List<VernacularRssSource> = listOf(
        tech("openai", "OpenAI", "https://openai.com/news", "https://openai.com/news/rss.xml"),
        tech("google-ai", "Google AI", "https://blog.google/technology/ai/", "https://blog.google/technology/ai/rss/"),
        tech("deepmind", "Google DeepMind", "https://deepmind.google/blog/", "https://deepmind.google/blog/rss.xml"),
        tech("nvidia", "NVIDIA", "https://blogs.nvidia.com/", "https://blogs.nvidia.com/feed/"),
        tech("huggingface", "Hugging Face", "https://huggingface.co/blog", "https://huggingface.co/blog/feed.xml"),
        tech("github", "GitHub Blog", "https://github.blog/", "https://github.blog/feed/"),
        tech("arxiv-ai", "arXiv AI", "https://arxiv.org/list/cs.AI/recent", "https://rss.arxiv.org/rss/cs.AI"),
        tech("arxiv-ml", "arXiv Machine Learning", "https://arxiv.org/list/cs.LG/recent", "https://rss.arxiv.org/rss/cs.LG"),
        tech("cloudflare", "Cloudflare", "https://blog.cloudflare.com/", "https://blog.cloudflare.com/rss/"),
        tech("k8s", "Kubernetes", "https://kubernetes.io/blog/", "https://kubernetes.io/feed.xml"),
        tech("techcrunch", "TechCrunch", "https://techcrunch.com/", "https://techcrunch.com/feed/"),
        tech("google-research", "Google Research", "https://blog.google/technology/research/", "https://blog.google/technology/research/rss/"),
        tech("nvidia-dev", "NVIDIA Developer", "https://developer.nvidia.com/blog", "https://developer.nvidia.com/blog/feed"),
        tech("aws-ml", "AWS Machine Learning", "https://aws.amazon.com/blogs/machine-learning/", "https://aws.amazon.com/blogs/machine-learning/feed/"),
        tech("azure", "Microsoft Azure", "https://azure.microsoft.com/blog/", "https://azure.microsoft.com/blog/feed/"),
        tech("apple-ml", "Apple Machine Learning", "https://machinelearning.apple.com/", "https://machinelearning.apple.com/rss.xml"),
        tech("meta-eng", "Meta Engineering", "https://engineering.fb.com/", "https://engineering.fb.com/feed/"),
        tech("fastai", "fast.ai", "https://www.fast.ai/", "https://www.fast.ai/atom.xml"),
        tech("arxiv-cv", "arXiv Computer Vision", "https://arxiv.org/list/cs.CV/recent", "https://rss.arxiv.org/rss/cs.CV"),
        tech("arxiv-nlp", "arXiv NLP", "https://arxiv.org/list/cs.CL/recent", "https://rss.arxiv.org/rss/cs.CL"),
        tech("arxiv-ro", "arXiv Robotics", "https://arxiv.org/list/cs.RO/recent", "https://rss.arxiv.org/rss/cs.RO"),
        tech("bair", "Berkeley AI Research", "https://bair.berkeley.edu/blog/", "https://bair.berkeley.edu/blog/feed.xml"),
        tech("stanford-ai", "Stanford AI Lab", "https://ai.stanford.edu/blog/", "https://ai.stanford.edu/blog/feed.xml"),
        tech("mit-news", "MIT News", "https://news.mit.edu/topic/artificial-intelligence2", "https://news.mit.edu/rss/topic/artificial-intelligence"),
        tech("distill", "Distill", "https://distill.pub/", "https://distill.pub/rss.xml"),
        tech("jmlr", "JMLR", "https://www.jmlr.org/", "https://www.jmlr.org/jmlr.xml"),
        tech("tc-ai", "TechCrunch AI", "https://techcrunch.com/category/artificial-intelligence/", "https://techcrunch.com/category/artificial-intelligence/feed/"),
        tech("verge", "The Verge", "https://www.theverge.com/", "https://www.theverge.com/rss/index.xml"),
        tech("verge-ai", "The Verge AI", "https://www.theverge.com/ai-artificial-intelligence", "https://www.theverge.com/rss/ai-artificial-intelligence/index.xml"),
        tech("wired", "WIRED", "https://www.wired.com/", "https://www.wired.com/feed/rss"),
        tech("ars", "Ars Technica", "https://arstechnica.com/", "https://feeds.arstechnica.com/arstechnica/index"),
        tech("mit-tr", "MIT Technology Review", "https://www.technologyreview.com/", "https://www.technologyreview.com/feed/"),
        tech("mit-tr-ai", "MIT Technology Review AI", "https://www.technologyreview.com/topic/artificial-intelligence/", "https://www.technologyreview.com/topic/artificial-intelligence/feed/"),
        tech("venturebeat", "VentureBeat AI", "https://venturebeat.com/category/ai/", "https://venturebeat.com/category/ai/feed/"),
        tech("engadget", "Engadget", "https://www.engadget.com/", "https://www.engadget.com/rss.xml"),
        tech("cnet", "CNET", "https://www.cnet.com/news/", "https://www.cnet.com/rss/news/"),
        tech("register", "The Register", "https://www.theregister.com/", "https://www.theregister.com/headlines.atom"),
        tech("zdnet", "ZDNet", "https://www.zdnet.com/", "https://www.zdnet.com/news/rss.xml"),
        tech("ieee", "IEEE Spectrum", "https://spectrum.ieee.org/", "https://spectrum.ieee.org/feeds/feed.rss"),
        tech("hn", "Hacker News", "https://news.ycombinator.com/", "https://news.ycombinator.com/rss"),
        tech("marktech", "MarkTechPost", "https://www.marktechpost.com/", "https://www.marktechpost.com/feed/"),
        tech("gradient", "The Gradient", "https://thegradient.pub/", "https://thegradient.pub/rss/"),
        tech("lwai", "Last Week in AI", "https://lastweekin.ai/", "https://lastweekin.ai/feed"),
        tech("ahead", "Ahead of AI", "https://magazine.sebastianraschka.com/", "https://magazine.sebastianraschka.com/feed"),
        tech("kdn", "KDnuggets", "https://www.kdnuggets.com/", "https://www.kdnuggets.com/feed"),
        tech("tds", "Towards Data Science", "https://towardsdatascience.com/", "https://towardsdatascience.com/feed"),
        tech("decoder", "THE DECODER", "https://the-decoder.com/", "https://the-decoder.com/feed/"),
        tech("simonw", "Simon Willison", "https://simonwillison.net/", "https://simonwillison.net/atom/everything/"),
        tech("infoq", "InfoQ AI", "https://www.infoq.com/ai-ml-data-eng/", "https://feed.infoq.com/AI-ML-Data-Eng/"),
        tech("sciencedaily", "ScienceDaily", "https://www.sciencedaily.com/news/computers_math/artificial_intelligence/", "https://www.sciencedaily.com/rss/computers_math/artificial_intelligence.xml"),
    )

    fun feedsForLoad(
        nowEpochMillis: Long = Clock.System.now().toEpochMilliseconds(),
    ): List<VernacularRssSource> {
        if (sources.isEmpty()) return emptyList()
        val window = (nowEpochMillis / 900_000L).toInt().coerceAtLeast(0)
        val start = (window * 10) % sources.size
        return (0 until 10).map { offset -> sources[(start + offset) % sources.size] }
    }

    private fun tech(
        id: String,
        name: String,
        homeUrl: String,
        rssUrl: String,
    ): VernacularRssSource = VernacularRssSource(
        publisherId = id,
        publisherName = name,
        homeUrl = homeUrl,
        rssUrl = rssUrl,
        language = AppLanguage.English,
        category = NewsCategory.Technology,
        tier = RssTier.National,
    )
}
