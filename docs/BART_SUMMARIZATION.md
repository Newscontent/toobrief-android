# ClearTake (BART) summarization — ops checkpoint

TooBrief **ClearTake** is the product name for automated ~55–75 word briefs
(powered by [`facebook/bart-large-cnn`](https://huggingface.co/facebook/bart-large-cnn)).
Pipeline: **extract → summarize → discard**.

1. Worker fetches the article URL (robots.txt via `robots_policy.may_fetch_page`).
2. `trafilatura` extracts main text **in memory only**.
3. Self-hosted BART (`summarizer` container, ONNX) produces a ClearTake brief.
4. Stored fields: `summary`, `lede`, `why_it_matters`, `takeaways`, `brief_pack`, `summary_origin`.
5. **Full HTML and body are never written to Postgres.**

## Production flags

```bash
BART_SUMMARY_ENABLED=true
BART_SHADOW_MODE=false
BART_SUMMARIZE_ALL=true
BART_INFERENCE_URL=http://summarizer:8080
BART_DAILY_BUDGET=5000
SUMMARIZER_MODEL=facebook/bart-large-cnn
SUMMARIZER_ONNX=true
SUMMARIZER_QUANTIZE=false
SUMMARIZER_MEM_LIMIT=3g
# Optional secondary only:
# HF_API_TOKEN=<server .env only — never commit>
```

- Shadow off → ClearTake text is written to `articles.summary` (shown in the app).
- Summarize-all → every published URL is attempted (not only “weak” RSS).
- Keep `SUMMARIZER_QUANTIZE=false` for `bart-large-cnn` — int8 mangles decoder quality.

## Fallback chain (never-fail)

ClearTake (self-hosted BART) → Gemini 70-word rewrite → clamped RSS/OG excerpt → headline stub.

Metrics: `GET /api/v1/admin/cleartake` (admin auth).
