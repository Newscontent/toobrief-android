# ClearTake (BART) summarization — ops checkpoint

EyeNewz **ClearTake** is the product name for automated ~55–75 word briefs
(powered by `facebook/bart-large-cnn`). Pipeline: **extract → summarize → discard**.

1. Worker fetches the article URL (robots.txt via `robots_policy.may_fetch_page`).
2. `trafilatura` extracts main text **in memory only**.
3. Hugging Face BART produces a ClearTake brief.
4. Stored fields: `summary`, `lede`, `why_it_matters`, `takeaways`, `brief_pack`, `summary_origin`.
5. **Full HTML and body are never written to Postgres.**

## Production flags

```bash
BART_SUMMARY_ENABLED=true
BART_SHADOW_MODE=false
BART_SUMMARIZE_ALL=true
BART_DAILY_BUDGET=2000
HF_API_TOKEN=<server .env only — never commit>
```

- Shadow off → ClearTake text is written to `articles.summary` (shown in the app).
- Summarize-all → every published URL is attempted (not only “weak” RSS).

## Fallback chain

ClearTake (BART) → RSS/OG merge → MetadataOnly Gemini → headline stub.
