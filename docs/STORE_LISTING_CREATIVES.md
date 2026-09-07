# Store listing creatives & share-led acquisition

Use after D1 retention is moving (see growth playbook). Skip heavy paid UA until D7 ≈ 15–20%.

## Screenshot pack (Play Store)

Shoot these 4 phone screens (light mode, India English):

1. **Feed card** — hero image, headline, brief, save/share visible, trust chip
2. **Mind Fuel ritual** — streak / learned today progress
3. **Discover** — Breaking / Today / Local / Sources sections
4. **Profile hub** — account card + stats + compact settings

Short description (≤80 chars):
`60-word news briefs. Source named. Open the original publisher for the full story.`

Full description angles (A/B later):
- Habit: “Replace doomscroll with a 10-story daily ritual.”
- Exam CA: “Current affairs briefs for exams — finish in minutes.”
- AI news: “What launched in AI today — explained simply.”

## Share-led acquisition (India-first)

Best early CAC: WhatsApp forwards.

In-app shares now format as:
- Bold headline
- 1–2 line brief
- Link
- Brand line: TooBrief · Mind Fuel for India

Postcard CTA: **Share on WhatsApp** with UTM on `shareUrl`.

Creative angles to seed in WhatsApp / Telegram / college groups:
1. Mind Fuel habit (streak screenshot)
2. Exam CA pack (Discover Today)
3. “60-second AI news” (feed card)

## Metrics gate before paid UA

| Metric | Gate |
|--------|------|
| D1 retention | Rising week-over-week |
| D7 retention | ≥ 15–20% before Meta/Google UA |
| Share rate | Rising |
| Notif disable rate | Flat or falling |

Pull retention: `GET /api/v1/analytics/retention?days=14` (API key required).

## Daily Spark push (ops)

Subscribed when notifications are enabled (`daily_spark` topic).

Admin send:
`POST /admin/notifications/daily-spark`

Prefer **1 evening reminder** + sparse breaking — not spam.
