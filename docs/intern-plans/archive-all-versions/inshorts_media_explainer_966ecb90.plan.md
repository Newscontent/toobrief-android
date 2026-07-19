---
name: Inshorts Media Explainer
overview: How Inshorts-style news apps source and display images/videos on cards, what formats they typically use (JPG/WebP/MP4 vs GIF/SVG), and how your Newscontent project implements the same pattern today.
todos: []
isProject: false
---

# How Inshorts Gets Images and Videos on Posts

## What the real Inshorts app does (industry pattern)

Inshorts is **not** a simple RSS reader. It is a **curated short-form news product** with a hybrid media pipeline:

```mermaid
flowchart TD
    Sources[Publisher sites / wires / agencies] --> Editors[Editorial team]
    Editors --> Summaries[60-word summaries written in-house]
    Sources --> MediaPick[Hero image or video clip selected]
    MediaPick --> CDN[Hosted on CDN / image service]
    Summaries --> API[Inshorts API feed]
    CDN --> API
    API --> App[Android/iOS app]
    App --> Card[Full-screen swipe card]
```

### Images (most cards)

- **Primary format:** static **JPEG / PNG / WebP** — not SVG.
- **Source:** picked from the original news article (hero image, agency photo, or editor-selected stock/editorial image).
- **Why not SVG:** SVG is vector markup for icons/UI. News hero images are photographs — raster formats only.
- **Delivery:** resized/compressed server-side, served from a CDN with fixed aspect ratio (~16:9 or card crop) so every card looks uniform in the vertical feed.

### Videos (video cards)

- **Primary format:** short **MP4 / HLS (.m3u8)** clips, usually **5–15 seconds**, often **muted and looping** in the feed (like Instagram/TikTok preview behavior).
- **Source options:**
  - Clip trimmed from publisher/agency footage
  - YouTube link embedded for longer stories
  - Sometimes a **poster frame (JPG)** shown until the clip loads
- **GIF:** rarely used in production feeds today. GIF is heavy and low quality; apps prefer **MP4/WebP loops** (smaller, sharper). Inshorts-style apps almost always use video elements, not animated GIFs.
- **SVG:** never used for video content.

### Key UX pattern

| Card type | What you see | Typical format |
|-----------|--------------|----------------|
| News card | Static hero image + 60-word text | JPG/WebP |
| Video card | Auto-playing short loop OR YouTube embed | MP4/HLS + poster JPG |
| Fallback | Category placeholder or publisher logo | Generated PNG/WebP |

---

## How your Newscontent project does it today

Your app already follows an **Inshorts-style feed** (`InshortsArticleCard` + vertical pager + ~70-word summaries). Media is **automatically extracted**, not hand-edited like real Inshorts.

### Step 1 — Backend discovers media at ingest time

When articles are pulled from RSS/API feeds, [`backend/api/ingest.py`](backend/api/ingest.py) extracts:

**Images** from:
- RSS `media_content` / enclosures
- Open Graph (`og:image`) and Twitter Card meta tags
- JSON-LD `image` / `thumbnailUrl`
- First `<img>` tags in article HTML

**Videos** from:
- RSS video enclosures (`video/mp4`, etc.)
- `<video>` / `<source src="...">` tags in HTML
- YouTube URLs (watch, embed, shorts, youtu.be)

```893:928:backend/api/ingest.py
def _video_url(entry) -> tuple[Optional[str], Optional[str]]:
  # RSS media_content, enclosures, HTML <video> tags, YouTube links
  ...
```

Direct playable formats detected: `.mp4`, `.webm`, `.mov`, `.m3u8`

### Step 2 — Fallback scrape if RSS has no image

[`backend/api/image_resolver.py`](backend/api/image_resolver.py) fetches the original article page and parses OG/Twitter/JSON-LD/body images. For YouTube it also sets a poster:

```228:234:backend/api/image_resolver.py
youtube_match = YOUTUBE_RE.search(html_text)
if youtube_match:
    video_id = youtube_match.group(1)
    return (
        f"https://www.youtube.com/watch?v={video_id}",
        f"https://i.ytimg.com/vi/{video_id}/hqdefault.jpg",
    )
```

### Step 3 — Image proxy endpoint

`GET /v1/articles/{id}/image?w=720` in [`backend/api/main.py`](backend/api/main.py):
1. Tries stored `image_url` / `poster_url`
2. Scrapes OG image from publisher page
3. Falls back to publisher favicon → category placeholder (`placehold.co`)
4. Proxies bytes with 24h cache (avoids hotlink blocking)

### Step 4 — App displays media on the card

[`ArticleHeroMedia.android.kt`](shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt):

```39:57:shared/src/androidMain/kotlin/com/prod/contentnews/feature/feed/ArticleHeroMedia.android.kt
if (article.mediaType == "video" && !article.videoUrl.isNullOrBlank()) {
    if (videoUrl.isYouTubeVideoUrl()) {
        ArticleHeroVideo(...)   // WebView embed
    } else {
        FeedVideoPlayer(...)    // ExoPlayer, muted, loops, plays when card is active
    }
    return
}
FallbackHeroImage(...)          // Coil 3 loads JPG/WebP via direct URL or proxy
```

**Image loading:** Coil 3 (`SubcomposeAsyncImage`) with URL chain in [`ArticleImageUrls.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/util/ArticleImageUrls.kt) — direct publisher URL first, then `/v1/articles/{id}/image` proxy.

**Video playback:** Media3 ExoPlayer for direct streams; WebView for YouTube. Only plays when the card is the active pager page.

---

## GIF / SVG / 5-second video — what your project supports

| Format | Supported? | Notes |
|--------|-----------|-------|
| JPG/JPEG/PNG/WebP | Yes | Primary image path; WebP thumbnail upgrades in ingest |
| MP4/WebM/MOV/HLS | Yes | ExoPlayer in feed; muted loop |
| YouTube | Yes | WebView embed, not native player |
| GIF | No explicit support | Coil might decode if server returns one, but no GIF-specific logic |
| SVG | No | Not in image regex or resolver; would fail as hero image |
| 5-sec clips | Partially | No server-side trimming; plays whatever length the source provides. `videoDurationMs` field exists in DB/API but is not populated or enforced |

---

## Real Inshorts vs your project — key difference

| | Real Inshorts | Your Newscontent app |
|--|--------------|---------------------|
| Content | Human editors write summaries + pick media | Automated RSS/API ingest + HTML scraping |
| Images | Curated, consistent crop/quality | Whatever publisher provides + fallbacks |
| Videos | Often custom 5–10s trimmed clips | Full source video or YouTube; loops in feed |
| GIF/SVG | Essentially never for hero media | Not supported |
| Uniform cards | Enforced by editorial + design system | Enforced by UI (fixed card layout + word padding) |

---

## If you want true Inshorts-like short video clips

That would require **new backend work** not present today:

1. **Video trimming** — FFmpeg job to cut first 5–10 seconds from source MP4
2. **Self-hosting** — upload trimmed clips to S3/Cloudflare R2 instead of hotlinking publisher URLs
3. **GIF → MP4 conversion** — if sources provide GIFs, transcode to MP4 for ExoPlayer
4. **Populate `video_duration_ms`** — filter feed to only surface clips under a max duration
5. **WiFi-only autoplay** — `videoWifiOnly` preference exists in models but is not wired to playback yet

None of this is implemented yet; the current pipeline is **scrape + proxy + play as-is**.
