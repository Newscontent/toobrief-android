---
name: Share postcard cards
overview: "Recommend an Inshorts-style in-feed share postcard: design creatives outside the app, upload via admin dashboard, insert between articles, and share a Play Store / website link with UTM campaign tags — no referral codes."
todos:
  - id: backend-postcards
    content: Add Postcard model, admin CRUD + image upload, GET /v1/postcards/active, postcard view/share events
    status: completed
  - id: dashboard-postcards
    content: "Add api-dashboard Postcards page: list, upload, enable/disable, share text edit"
    status: completed
  - id: app-feed-insert
    content: Introduce FeedPage model, insert postcard every N in VerticalPager, SharePostcardCard + shareText with UTM
    status: completed
  - id: seed-verify
    content: Upload one creative, verify in-feed insert and share event; document ops workflow
    status: completed
isProject: false
---

# In-feed share postcards (Inshorts-style)

## How Inshorts does it (what we mirror)

Inshorts treats the postcard as a **first-class feed page**, not an overlay ad:

- Full-bleed designed creative (quote + illustration baked into the art)
- Swiped like a news card in the vertical pager
- Shown every ~N stories (their cadence varies; we already fire analytics every 8 pages)
- Primary CTA **Share App** → OS share sheet with marketing copy + app download link
- Creatives are **CMS assets**, not per-user invite codes

We will copy that product shape. We will **not** add referral codes, invite graphs, or Play Install Referrer attribution.

## Recommended product shape for TooBrief

```mermaid
flowchart TB
  Design[Design in Figma or Canva] --> Upload[Admin uploads PNG or WebP]
  Upload --> Store[S3 or local media URL]
  Store --> Row[postcard row in DB]
  Row --> PublicAPI["GET /v1/postcards/active"]
  PublicAPI --> App[App inserts card every N articles]
  App --> Share[Share App button]
  Share --> Link["toobrief.com or Play URL + UTM"]
  App --> Events[postcard_view and postcard_share events]
```

**Content model:** image-first. Design the whole card outside (like the Inshorts screenshot). Optionally store short share caption separately for WhatsApp text. Do **not** try to recreate quote typography in Compose for v1 — that fights brand design and slows iteration.

**Insert rule:** every **8** article swipes in My Feed (reuse the existing `page % 8 == 7` cadence in [`FeedScreen.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)). Cap at 1 postcard per session window if multiple actives exist (rotate by `sort_order` / `updated_at`).

**Share payload (no referral codes):**

```
Mind Fuel for India — short news that actually teaches you something.
https://toobrief.com/?utm_source=toobrief_app&utm_medium=postcard&utm_campaign=share_app&utm_content={postcard_id}
```

Use Play Store URL later when the listing is live; until then keep `toobrief.com` (same as Settings today). UTM is enough to see “postcard shares drove site visits” in analytics — without invite codes.

## What we build

### 1. Backend — postcard registry + upload

New table `postcards` in [`models.py`](trusted-news/backend/api/models.py):

- `id`, `title` (admin label)
- `image_url` (required)
- `share_text` (caption for OS share sheet)
- `cta_label` (default `Share App`)
- `enabled`, `sort_order`
- `insert_every_n` (default 8)
- `starts_at` / `ends_at` (optional scheduling)
- timestamps

Admin APIs in [`admin_routes.py`](trusted-news/backend/api/admin_routes.py) (mirror notifications pattern):

- `GET /api/v1/admin/postcards`
- `POST /api/v1/admin/postcards` (metadata)
- `POST /api/v1/admin/postcards/upload` → store via existing [`media_storage.upload_file`](trusted-news/backend/api/media_storage.py) (S3 when configured; else local `MEDIA_STORAGE_DIR` + public URL)
- `PATCH /api/v1/admin/postcards/{id}` (enable/disable, copy, schedule)
- `DELETE /api/v1/admin/postcards/{id}`

Public app API:

- `GET /v1/postcards/active` → list of currently enabled, in-window postcards (image URL, share text, CTA, insertEveryN)

Events (extend existing events pattern, no invite system):

- `POST /api/v1/events/postcard` with `{ postcardId, action: view|share }`

### 2. Admin dashboard — manage creatives

New page in [`api-dashboard`](api-dashboard/src/) (nav entry next to Notifications):

- List postcards with preview thumbnail, enabled toggle, sort
- Create/edit form: title, share text, CTA, insert every N, schedule
- **Upload image** control (file picker → upload endpoint) — this is the main CMS action you asked for
- Preview of how share text will look

Ops workflow: design → export 9:16 or feed-card aspect WebP/PNG → upload → enable → app shows it on next fetch/cache refresh.

### 3. App — insert postcard pages in the feed

Today the pager is `List<Article>` only ([`FeedScreen.kt`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt)). Change:

1. Introduce a small UI model, e.g. `sealed class FeedPage { data class Story(article); data class Postcard(card); data object CaughtUp }`
2. In [`FeedViewModel`](trusted-news/shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedViewModel.kt) (or a pure mapper), build pages from articles + active postcard config: insert postcard after every N stories
3. New composable `SharePostcardCard` — full-bleed `AsyncImage` + bottom CTA button (Inshorts layout)
4. CTA calls existing [`shareText`](trusted-news/shared/src/androidMain/kotlin/com/prod/contentnews/platform/ShareText.android.kt) with postcard `share_text` + UTM link; fire share event
5. On settle on postcard page, fire view event (replace the empty `feed_native_slot` impression for this placement)
6. Fetch active postcards on feed refresh; cache in memory/DataStore for offline grace

Keep Settings “Share TooBrief” as-is (same destination URL family).

### 4. Tracking (marking without referral codes)

| Signal | Where | Purpose |
|--------|--------|---------|
| Postcard viewed | `events/postcard` view | Creative reach |
| Share tapped | `events/postcard` share | Intent to invite |
| UTM on link | `utm_campaign=share_app` + `utm_content=postcard_id` | Site/Play analytics for which creative drove clicks |
| Admin analytics row | optional count on postcard list | Ops sees which creative shares most |

**Explicitly out of scope:** referral codes, invite rewards, Install Referrer, “User A invited User B”.

## Design / creative guidelines (for whoever designs outside)

- Aspect: tall feed card (same viewport as article card; ~9:16 safe)
- Bake quote + illustration into the image (no floating badges)
- Leave a clear bottom safe zone for the real **Share App** button (do not put a fake button in the artwork)
- Brand: TooBrief, not Inshorts; avoid cream+terracotta cliché if it fights existing app chrome — match TooBrief colors
- Export WebP ≤ ~300KB when possible

## Rollout order

1. Backend model + upload + public active endpoint  
2. Dashboard Postcards page  
3. App `FeedPage` mapper + `SharePostcardCard` + events  
4. Seed 1–2 creatives, verify insert cadence and WhatsApp share preview  
5. Ship; iterate creatives without app releases

## Why this recommendation

- Matches how Inshorts actually feels (designed interstitial + Share App)
- Matches what you asked: **design outside → upload → show in app**
- Uses existing share + media plumbing; no invite-system complexity
- UTM + share events give enough “marking” to learn which creatives drive interest, without referral codes
