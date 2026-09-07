---
name: Unique feed swipe
overview: "90-day plan to make TooBrief an AI-for-everyone habit app (not an Inshorts clone), grow addicted daily use with free monetization, and chase ₹20L without selling premium."
todos:
  - id: reposition-ai
    content: "Reposition product as AI-for-everyone (models, tools, how-to) not general news"
    status: pending
  - id: category-hubs
    content: "Add user-facing category hubs (For Everyone, Models, HowTo, Tools, Jobs, Builders, Companies) with All + onboarding multi-select"
    status: pending
  - id: signal-deck-ux
    content: "Ship Signal Deck swipe (peek + depth) to break Inshorts look-alike"
    status: pending
  - id: digest-cards
    content: "Add ModelWatch + HowToTry card types and daily AI digest notifications"
    status: pending
  - id: habit-loop
    content: "Add fixed evening digest push, simple streak, and explain-simply language"
    status: pending
  - id: monetize-free
    content: "Wire non-premium revenue - native ads, labeled sponsors, AI-tool affiliates"
    status: pending
  - id: growth-engine
    content: "Run daily Reels/Shorts + WhatsApp digests feeding installs for 90 days"
    status: pending
isProject: false
---

# TooBrief 90-day plan: beat Inshorts + AI habit + ₹20L path

## Honest lock (read this first)
- **₹20 lakh in 3 months without premium is hard**, not impossible. Pure AdMob rarely hits that for a new app. The workable path is **habit product + content distribution + mixed free monetization** (ads + affiliates + 1–2 brand sponsors).
- **Assumption locked:** India-first English, bootstrapped founder growth (daily AI Shorts/Reels + app digests), **no premium packs for 90 days**, AI-for-everyone positioning (not another general Inshorts).

Rough reality check (order-of-magnitude):
- AdMob alone for ~₹6.7L/month usually needs **large DAU** (often tens of thousands+ with solid RPM) — rare from zero in 90 days.
- **Faster money lever:** 1–2 AI-tool / edtech **sponsorships** + affiliates (₹2–8L each possible with a growing audience) beside ads.

Treat ₹20L as a **stretch target**. The plan below is built to maximize odds while still shipping a world-class niche product.

---

## Awesome feature set (both tech + non-tech)

Ship fewer features, each doing a hard job. Dual-audience rule: every screen has a **Simple** path and a **Pro** path (same story, two depths).

### Must-build (makes the app uniquely helpful)
1. **Dual-layer brief** — every story: *Simple take* (3 lines for anyone) + *Pro take* (model names, links, why it matters for builders). Toggle one tap.
2. **ModelWatch hub** — living list of AI models (GPT / Claude / Gemini / open-source): what it is, free vs paid, best for, “new today” badge.
3. **HowToTry cards** — swipeable recipes: “Summarize PDF”, “Write invoice email”, “Study with flashcards” — 3 steps + Try link. Non-tech gold; tech people still share them.
4. **Today stack (5–8 cards)** — not infinite junk. Finish = “You’re caught up.” Habit > endless feed.
5. **Signal Deck swipe** — unique motion (peek + depth) so UX ≠ Inshorts.
6. **Daily digest push (fixed time)** — “Tonight’s AI in 3 minutes.”

### Strong next (world-class polish)
7. **Follow tracks** — follow Models / Companies / Topics (OpenAI, Nvidia, Jobs+AI, Privacy). Feed prioritizes follows.
8. **Ask TooBrief (lightweight)** — type a question → answers only from today’s briefs + HowToTry cards (no hallucinated chat encyclopedia). Great for both audiences.
9. **Save + Learning list** — saved HowToTry as a personal “AI skills” checklist with done marks.
10. **Share as story card** — beautiful 1-image “explain to WhatsApp family” card (viral for non-tech).
11. **Compare mode** — “GPT vs Claude vs Gemini for students / coding / images” one-screen chooser.
12. **Hindi + English** — already partly there; make Simple layer bilingual-ready.

### Do later (avoid feature bloat now)
- Full chatbot with web browsing
- Social comments / posts
- Coins, premium, courses marketplace
- Broad Bollywood/district news as core identity

### Dual-audience map
| Person | They open TooBrief for | Feature they love |
|---|---|---|
| Non-tech | “What changed? Can I use it?” | Simple take, HowToTry, digest, share cards |
| Tech / builder | “What shipped? Should I care?” | Pro take, ModelWatch, Compare, follow tracks |

## Category options (everyone picks what they get)

Yes — category hubs so each user gets **their full “all”**, not one mixed dump.

Uses existing onboarding topics + feed chips + `favoriteTopics` / `NewsCategory`, upgraded into simple hubs.

### Hubs users choose
| Hub | For | They get all of |
|---|---|---|
| **For Everyone** | Non-tech default | Simple AI news, daily life, HowToTry |
| **New AI Models** | Both | Model launches + ModelWatch |
| **How to Use AI** | Non-tech heavy | Step-by-step recipes |
| **Tools & Apps** | Both | ChatGPT, Gemini, Claude, Copilot, etc. |
| **Jobs & Careers** | Both | Hiring, layoffs, AI skills |
| **Builders / Tech** | Tech | Dev tools, OSS, cloud, security |
| **Companies** | Tech-leaning | OpenAI, Google, Meta, Nvidia… |
| **India + AI** | Your market | Policy, education, startups |
| **Science & Future** | Curious | Robotics, space, research (light) |

**All** = everything from hubs they selected. Settings can add/remove anytime. Digest push follows selected hubs only.

Non-tech default pick: For Everyone + How to Use AI + New AI Models.  
Tech default pick: Builders + Companies + New AI Models + Jobs.  
Bollywood / district / mandi stay **off by default**.

## What must change vs Inshorts

Inshorts wins on: any news, 60-word swipe, mass brand.

TooBrief wins on: **one job** — *“Every day I understand what AI changed and how to use it — whether I’m a student or an engineer.”*

| Keep | Cut / deprioritize (90 days) | Add |
|---|---|---|
| Vertical brief feed | Generic news + Bollywood/district as core | Dual-layer, ModelWatch, HowToTry |
| Offline cache | Inshorts-looking layout | Today stack + Signal Deck |
| Open original + save | Premium | Digest push |
| Topic prefs | Flat messy category dump | **Hub categories → get all per path** |
| No forced login | | Compare, follow tracks |

---

## Product vision (next 90 days)

```mermaid
flowchart LR
  openApp[Open app] --> signalDeck[Signal Deck swipe]
  signalDeck --> modelCard[ModelWatch]
  signalDeck --> howtoCard[HowToTry]
  signalDeck --> briefCard[Plain AI brief]
  push[Evening digest push] --> openApp
  reels[Shorts and Reels] --> install[Install]
  install --> openApp
  openApp --> affiliate[Try tool CTA labeled]
  openApp --> ads[Native ad between cards]
```

**Three card types in one deck (same swipe, different content):**
1. **Brief** — what happened today (plain language)
2. **ModelWatch** — “New model X — what it is / who it’s for / free or paid”
3. **HowToTry** — “Do this in ChatGPT/Gemini in 2 minutes” (steps, screenshots later)

Non-tech people stay because every swipe answers: *What?* → *Why care?* → *How try?*

---

## UX work (so it doesn’t look copied)

Ship **Signal Deck** in [`FeedScreen.kt`](shared/src/commonMain/kotlin/com/prod/contentnews/feature/feed/FeedScreen.kt):
- Next-card peek + scale/parallax while swiping
- Cinematic hero + glass brief sheet (not Inshorts split layout)
- Pill “Open original” instead of full-width Tap-to-read bar
- Rename `InshortsArticleCard` → `SignalDeckCard`

This is necessary **brand proof**, not the whole business.

---

## Addiction loop (ethical habit, not manipulation)

Daily loop:
1. **Same time push** (e.g. 8:00 PM): “Today’s 5 AI updates — 3 minutes”
2. Open → 5–8 Signal Deck cards max in “Today” stack (scarcity beats infinite scroll fatigue)
3. Soft streak + “You’re caught up” end card (completion dopamine)
4. Optional share card: “Explain this AI news to a friend” (viral without spam)

Do **not** add infinite junk scroll, fake urgency badges, or hard paywalls.

---

## Growth (how people find you)

Without huge ad spend, **distribution is the product**:
- Daily 30–45s Reel/Short: “New AI model explained in simple Hindi/English”
- CTA → app / digest link
- WhatsApp/Telegram channel: same digests as push (many Indians prefer this)
- SEO page on toobrief.com for each ModelWatch (“What is GPT‑X? Simple guide”)

Target milestones (stretch but directional):
- Month 1: 5–10k installs, 1–2k DAU
- Month 2: 25–40k installs, 5–8k DAU
- Month 3: 80k+ installs, 15k+ DAU **or** smaller DAU + strong sponsor pipeline

If you only build features and post lightly, ₹20L is unrealistic.

---

## Monetization without premium (options to keep)

**Keep these revenue options ready (no premium):**
1. **Native ads** between every N stories (polite, not full-screen spam at start)
2. **Labeled sponsored explainers** (“Sponsored • How Notion AI helps students”)
3. **Affiliate CTAs** on HowToTry cards (ChatGPT Plus, Gemini, Cursor, courses — disclose)
4. **Newsletter / WhatsApp sponsor** (one slot per week — high CPM for brands)
5. Later (after 90 days): B2B “AI brief for companies” — still not consumer premium

**Do not ship now:** subscriptions, coins, gated articles.

**₹20L path that can work:**
- ₹8–12L → 1–2 category sponsors (edtech / AI tools / banks “AI literacy”)
- ₹4–6L → affiliates + performance deals
- ₹2–4L → ads + WhatsApp digest sponsorships  
Miss any of those and number slips — product quality alone won’t print ₹20L.

---

## 90-day execution (week-by-week)

### Days 1–14 — Focus
- Freeze broad “random India news” as core identity
- Ship Signal Deck UX
- Feed taxonomy: **Today / Models / How to use / Tools** (map existing AI-heavy categories; hide noise topics from default)
- Write 10 ModelWatch + 10 HowToTry templates (editorial, even if RSS-backed briefs stay)

### Days 15–45 — Habit
- Daily digest push + channel
- Explain-simply mode
- Streak + “caught up” end state
- Start Reels cadence (daily)
- Soft native ads (if policy-ready) OR affiliate only until volume grows

### Days 46–90 — Revenue push
- Package sponsor media kit (DAU, open rates, demos)
- Pitch 20 AI/edtech brands; land 1–2
- Double down on best-performing HowToTry affiliates
- Measure: D1/D7 retention, digest open rate, cards-per-session, revenue mix

---

## World-best bar (practical definition)

Not “more features than Inshorts.” World-best in **one niche**:
- Clearest AI explainers for non-tech users in India
- Most addictive **3-minute daily ritual**
- Cleanest swipe UX that doesn’t look stolen
- Trust: always open original + labeled commerce

---

## Engineering scope when you say “build”

Phase A (product UX): Signal Deck in `FeedScreen.kt`  
Phase B (content types): ModelWatch / HowToTry flags from backend/RSS enricher  
Phase C (habit): digest notifications + streak prefs  
Phase D (money): AdMob native + labeled affiliate slots  

Do **not** start Phase D heavy before Phases A–C have retention.

---

## Decision defaults (locked unless you override)
- Positioning: **AI-for-everyone**, not general news
- Monetization: **ads + sponsors + affiliates**, no premium 90 days
- Growth: **daily short video + digests** required for ₹20L path
- UX differentiator: **Signal Deck**
