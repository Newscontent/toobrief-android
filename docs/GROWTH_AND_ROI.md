# EyeNewz growth, coaching, and ROI

## Positioning
**Mind Fuel for India** — replace 20 minutes of brain-rot with 8 minutes of learning dopamine (AI + current affairs + careers).

## Share templates (in-app)
Feed share sends:
- Headline
- ~100-word brief
- Original URL

Encourage WhatsApp / Telegram forwards of story cards.

## Coaching / college digests (B2B)
1. Daily **Current Affairs** hub export (10 briefs) as PDF or WhatsApp channel.
2. Weekly **AI for exams / interviews** pack from New AI Models + How to Use AI.
3. White-label option later: institute logo + EyeNewz briefs.

Pilot: 1–2 coaching centers in Tier-1/2 cities; measure weekly open rate.

## Monetization timeline
| Stream | When | Notes |
|--------|------|-------|
| Feed native ads | After D7 retention > 20% | Existing `feed_native_slot` impression hook |
| Affiliates (AI tools, courses) | Month 3+ | Link from Tools & Apps / How to Use AI hubs |
| Coaching digests | Month 4+ | Highest India fit |
| Premium (optional) | After 90 days free | Offline packs, no ads, streaks |

## What we will not do
- Instagram/Reels clone
- Unattributed social scrapes
- Ragebait celebrity carousels as the core feed

## Metrics that matter
- Pull-to-refresh → new story rate
- Stories finished per session
- Share rate of briefs (WhatsApp format)
- Weekly active readers (not vanity installs alone)
- **D1 / D7 retention** — `GET /api/v1/analytics/retention?days=14`
- Notification open (`notif_open`) vs disable rate
- Ritual complete rate (`ritual_complete`)
- Discover section taps (`discover_section_tap`)

See also: [STORE_LISTING_CREATIVES.md](STORE_LISTING_CREATIVES.md) for Play Store screenshots and share-led acquisition.
