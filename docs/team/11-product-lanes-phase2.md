# Product lanes — Phase 2 (anti–brain-rot TooBrief)

TooBrief is not another Inshorts clone. Positioning: **signal that upgrades you** — short cards with purpose lanes for different ages and goals.

## Lanes

| Lane | Audience | Card promise |
|------|----------|--------------|
| **Exam & Current Affairs** | UPSC / SSC / Board aspirants | Fact brief + “why it matters for exams” + weekly revision pack |
| **AI / LLM / Tech / Layoffs** | Builders & job seekers | Model drops, paper digests, hiring/layoff signals |
| **Curiosity / Civic IQ** | Teens & parents | Science, schemes, finance literacy — dopamine from *learning*, not gossip |

## Anti–brain-rot mechanics

1. **Daily streak for “learned cards”** — count cards the user finished (dwell + open source optional), not raw scroll minutes.
2. **Explain mode** — 60–100 word brief + 3 bullet takeaways + optional 1-question quiz.
3. **Open original remains primary** — we never claim full-article rights; summaries decide if a story is worth time.
4. **No celebrity-gossip growth loop** — volume from gossip is out of scope for core ranking.

## Age groups

- **Students** — replace endless reels with exam/current-affairs packs and curiosity science.
- **Tech youth** — AI/LLM/layoff lane keeps builders informed without Twitter doomscroll.
- **Parents / older readers** — schemes, finance, civic explainers in the same short format.

## Implementation notes (when building Phase 2)

- **Done:** article payload includes optional `takeaways`, `quizPrompt`, `quizOptions`, `quizAnswerIndex` from AI enrichment.
- **Done:** Exam & Current Affairs + Curiosity & Civic hubs; Explain mode on feed cards; local learned-card streak (DataStore).
- Keep English-first quality; bilingual Hindi current affairs only after English pipeline is stable.
- Streak sync via `/v1/sync` remains optional/future.

## Success metrics

- D1/D7 retention on “learned streak”
- % of sessions that open at least one original source
- Topic depth: AI / Schemes / Layoffs each serving ≥20 distinct articles / day
