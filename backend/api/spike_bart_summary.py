#!/usr/bin/env python3
"""Phase 0 spike: extract → BART → faithfulness report for sample URLs.

Usage (from backend/api with deps installed):
  export HF_API_TOKEN=...
  export BART_SUMMARY_ENABLED=true
  python spike_bart_summary.py

Does not persist article bodies. Prints latency and gate results only.
"""

from __future__ import annotations

import json
import os
import statistics
import sys
import time
from pathlib import Path

import httpx

# Allow running from repo root or api/
_HERE = Path(__file__).resolve().parent
if str(_HERE) not in sys.path:
    sys.path.insert(0, str(_HERE))

from bart_summary_service import (  # noqa: E402
    BART_FAITHFULNESS_MIN,
    bart_enabled,
    build_lumen_brief,
    call_bart_summarize,
)
from extraction import extract_article_text  # noqa: E402
from summarize import count_words, faithfulness_score  # noqa: E402

SAMPLE_URLS = [
    "https://techcrunch.com/",
    "https://www.bbc.com/news",
    "https://www.theverge.com/",
]


def _candidate_urls() -> list[str]:
    env_urls = os.getenv("BART_SPIKE_URLS", "").strip()
    if env_urls:
        return [u.strip() for u in env_urls.split(",") if u.strip()]
    # Prefer live feed URLs when DATABASE_URL is available.
    try:
        from models import ArticleRow, create_session_factory

        database_url = os.getenv(
            "DATABASE_URL",
            "postgresql://news:news@127.0.0.1:5432/trusted_news",
        )
        SessionLocal = create_session_factory(database_url)
        with SessionLocal() as session:
            rows = (
                session.query(ArticleRow.original_url, ArticleRow.headline)
                .filter(ArticleRow.publish_status == "published")
                .order_by(ArticleRow.published_at_epoch_millis.desc())
                .limit(20)
                .all()
            )
            if rows:
                return [f"{url}|||{headline}" for url, headline in rows if url]
    except Exception as exc:
        print(f"note: could not load feed URLs ({exc}); using homepage samples")
    return SAMPLE_URLS


def main() -> int:
    report: dict
    if not bart_enabled():
        print(
            "SKIP: set HF_API_TOKEN and BART_SUMMARY_ENABLED=true to run the spike."
        )
        report = {
            "status": "skipped",
            "reason": "BART not enabled or HF_API_TOKEN missing",
            "model": os.getenv("HF_BART_MODEL", "facebook/bart-large-cnn"),
            "next_steps": [
                "Revoke any HF token pasted in chat; create a new token",
                "Set HF_API_TOKEN and BART_SUMMARY_ENABLED=true in backend/.env",
                "Keep BART_SHADOW_MODE=true until gate pass rate is healthy",
                "Re-run: python spike_bart_summary.py",
            ],
        }
        out_path = _HERE / "bart_spike_report.json"
        out_path.write_text(json.dumps(report, indent=2), encoding="utf-8")
        print(json.dumps(report, indent=2))
        print(f"wrote {out_path}")
        return 0

    results = []
    latencies: list[float] = []
    with httpx.Client(follow_redirects=True, timeout=45.0) as client:
        for entry in _candidate_urls()[:20]:
            if "|||" in entry:
                url, headline = entry.split("|||", 1)
            else:
                url, headline = entry, entry
            started = time.perf_counter()
            row = {
                "url": url,
                "headline": headline[:120],
                "ok": False,
            }
            try:
                extracted = extract_article_text(client, url)
                if extracted is None:
                    row["error"] = "extract_failed"
                    results.append(row)
                    continue
                raw = call_bart_summarize(client, extracted.text)
                brief = build_lumen_brief(raw, extracted.text, headline=headline)
                elapsed_ms = (time.perf_counter() - started) * 1000
                latencies.append(elapsed_ms)
                row.update(
                    {
                        "ok": brief is not None,
                        "latency_ms": round(elapsed_ms, 1),
                        "source_words": extracted.word_count,
                        "summary_words": count_words(brief.summary) if brief else 0,
                        "faithfulness": round(
                            brief.faithfulness
                            if brief
                            else faithfulness_score(raw, extracted.text),
                            3,
                        ),
                        "threshold": BART_FAITHFULNESS_MIN,
                        "summary": (brief.summary if brief else raw)[:280],
                        "lede": brief.lede if brief else "",
                    }
                )
            except Exception as exc:
                row["error"] = str(exc)[:200]
                row["latency_ms"] = round((time.perf_counter() - started) * 1000, 1)
            results.append(row)
            extracted = None  # noqa: F841

    ok = [r for r in results if r.get("ok")]
    report = {
        "status": "ok",
        "attempted": len(results),
        "passed_gate": len(ok),
        "pass_rate": round(len(ok) / len(results), 3) if results else 0,
        "latency_p50_ms": round(statistics.median(latencies), 1) if latencies else None,
        "latency_p95_ms": round(
            statistics.quantiles(latencies, n=20)[18], 1
        )
        if len(latencies) >= 20
        else (max(latencies) if latencies else None),
        "results": results,
    }
    out_path = _HERE / "bart_spike_report.json"
    out_path.write_text(json.dumps(report, indent=2), encoding="utf-8")
    print(json.dumps({k: v for k, v in report.items() if k != "results"}, indent=2))
    print(f"wrote {out_path}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
