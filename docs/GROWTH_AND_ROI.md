# TooBrief growth, coaching, and ROI

## Positioning
**Mind Fuel for India** — replace 20 minutes of brain-rot with 8 minutes of learning dopamine (AI + current affairs + careers).

## Competitive differentiation (from Inshorts Group intel)

| Steal | Skip |
|-------|------|
| Notification open-rate loop + lane copy | Public UGC / 700-district hyperlocal video |
| Share + creative packs (postcard / WhatsApp) | Matching 100+ person content ops |
| Light personalization (topics + read history) | Social graph / follow creators |
| Ad Ops readiness after D7 retention gate | Entertainment/festival poster factory as core feed |
| GenAI for summaries + caption variants | Full K8s / Redis Enterprise premature scale |

TooBrief wins as **learning-utility short news**, not “another Inshorts” or “Public lite.”

## Notification product loop (priority 1)
- Lane templates: Exam / AI / Civic / Breaking with A/B titles (`notification_templates.py`)
- Daily cap (`NOTIFICATION_MAX_PER_DAY`, default 6) + IST quiet hours 22:00–07:00
- Open rate: `push_open` events + `notifications.open_count`; admin A/B stats
- Prefer “why this matters for you” over generic breaking blasts

## Share templates (in-app)
Feed share sends:
- Headline
- ~100-word brief
- Original URL

Learned cards surface **Share this brief →**. Weekly postcard packs via admin (caption variants + cadence status). Encourage WhatsApp / Telegram forwards.

## Light personalization
- Onboarding favorite topics map onto categories
- Read / learned / share history boosts ranking before full account sync
- No Public-style follow graph

## Coaching / college digests (B2B)
1. Daily **Current Affairs** hub export (10 briefs) as PDF or WhatsApp channel.
2. Weekly **AI for exams / interviews** pack from New AI Models + How to Use AI.
3. White-label option later: institute logo + TooBrief briefs.

Pilot: 1–2 coaching centers in Tier-1/2 cities; measure weekly open rate.

## Hindi expansion (gated)
English pipeline first. Then **Hindi Exam & Current Affairs only** — see [team/13-hindi-exam-lane.md](team/13-hindi-exam-lane.md). No vernacular video stack.

## Monetization timeline
| Stream | When | Notes |
|--------|------|-------|
| Feed native ads | After D7 retention > 20% | `/api/v1/ads/status` gate; Ad Ops checklist in [team/14-ad-ops-checklist.md](team/14-ad-ops-checklist.md) |
| Affiliates (AI tools, courses) | Month 3+ | Link from Tools & Apps / How to Use AI hubs |
| Coaching digests | Month 4+ | Highest India fit |
| Premium (optional) | After 90 days free | Offline packs, no ads, streaks |

Force-open ads only with `ADS_FORCE_ENABLE=1` (emergencies / QA).

## What we will not do
- Instagram/Reels clone
- Unattributed social scrapes
- Ragebait celebrity carousels as the core feed
- Public-style UGC / district citizen journalism

## Metrics that matter
- Notification open rate → app open → ≥1 learned card
- Share rate per 100 finished cards
- D1 / D7 retention on engagement (learned preferred)
- Pull-to-refresh → new story rate
- Stories finished per session
- Share rate of briefs (WhatsApp format)
- Weekly active readers (not vanity installs alone)
- Exam / AI / Civic lane depth (≥20 distinct quality cards/day each)
- Organic installs via postcard UTMs before paid UA
- **D1 / D7 retention** — `GET /api/v1/analytics/retention?days=14`
- Notification open (`notif_open`) vs disable rate
- Ritual complete rate (`ritual_complete`)
- Discover section taps (`discover_section_tap`)

See also: [STORE_LISTING_CREATIVES.md](STORE_LISTING_CREATIVES.md) for Play Store screenshots and share-led acquisition.
