"""Tests for in-memory extraction helpers (no network)."""

from __future__ import annotations

from extraction import truncate_lead_biased


def test_truncate_lead_biased_keeps_prefix():
    words = " ".join(f"w{i}" for i in range(50))
    out = truncate_lead_biased(words, max_words=20)
    assert out.startswith("w0 ")
    assert len(out.split()) == 20


def test_truncate_short_unchanged():
    text = "short article text here"
    assert truncate_lead_biased(text, max_words=900) == text
