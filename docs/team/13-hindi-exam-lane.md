# Hindi Exam & Current Affairs lane (gated)

**Status:** Planned — do not start until the English Mind Fuel pipeline is stable.

## Why Hindi (and why only exams)

Inshorts Group hiring and Public’s 12-language scale show Hindi/regional as a growth lever. TooBrief should **not** chase entertainment Hindi or vernacular video. Highest ROI: **Hindi Exam & Current Affairs** for UPSC/SSC/board aspirants who already use English TooBrief for AI/tech.

## Preconditions (all must be true)

1. English Exam & Current Affairs hub serves ≥20 distinct quality cards/day for 14 consecutive days.
2. Admin reject-only publish is live and backlog is under control.
3. D7 engagement retention is measurable in admin Analytics (even if still below ads gate).
4. At least one bilingual editor (or AI + human QA) available for daily review.

## Scope (v1)

- Language: Hindi (`hi`) summaries + headlines; link-out to original still required.
- Categories: Education / GovernmentPolicies / Politics / India mapped into Exam hub.
- Sources: PIB, MyGov, major Hindi CA RSS (licensed/attribution-safe only).
- Push: reuse `exam` lane templates with Hindi copy variants later.
- UI: existing Hindi strings if present; content language filter on feed.

## Out of scope

- Public-style UGC, district feeds, short video creation
- Full Hindi entertainment / festival poster factory as core product
- Auto-translate of entire English corpus without QA

## Rollout steps

1. Add Hindi CA RSS sources behind feature flag `HINDI_EXAM_INGEST=1`.
2. Store `language=hi` on articles; feed filter by user language preference.
3. Admin queue filter: Pending → Hindi Exam.
4. Soft launch to users who set language=hi in onboarding.
5. Measure: Hindi learned rate, share rate, push open rate vs English Exam.

## Success

- Hindi Exam D7 retention within 5 pts of English Exam cohort
- No increase in copyright / quality complaints
- Ops time ≤ 30 min/day for Hindi QA
