"""Tests for EyeNewz 80-word summary clamping and rewrite gates."""

from __future__ import annotations

from summarize import (
    FEED_SUMMARY_WORD_LIMIT,
    FEED_SUMMARY_WORD_MIN,
    clamp_context_line,
    clamp_summary_words,
    count_words,
    needs_brief_rewrite,
)


def test_clamp_summary_never_pads():
    short = "Court ordered release of protesters without criminal records."
    out = clamp_summary_words(short)
    assert out == short
    assert count_words(out) < FEED_SUMMARY_WORD_MIN


def test_clamp_summary_trims_at_sentence_boundary():
    first = " ".join(f"alpha{i}" for i in range(40)) + "."
    second = " ".join(f"beta{i}" for i in range(50)) + "."
    text = f"{first} {second}"
    out = clamp_summary_words(text, limit=70)
    assert count_words(out) <= 70
    assert out.rstrip().endswith(".") or out.endswith("…")
    assert "beta0" not in out or count_words(out) <= 70


def test_clamp_summary_hard_cap():
    words = " ".join(f"w{i}" for i in range(120))
    out = clamp_summary_words(words)
    assert count_words(out) == FEED_SUMMARY_WORD_LIMIT
    assert out.endswith("…")


def test_needs_brief_rewrite_for_short_and_filler():
    assert needs_brief_rewrite("Too short.", "LicensedSummary")
    filler = (
        "A short lead. This Technology briefing from Publisher summarizes the key update above. "
        "Tap below to open the complete article at the source for full coverage and context."
    )
    assert needs_brief_rewrite(filler, "LicensedSummary")


def test_needs_brief_rewrite_false_for_good_brief():
    good = (
        "CJP spokesperson Saurav Das said that if the Supreme Court is saying people who have "
        "FIRs against them should not be released, then it is not acceptable to the group. "
        "The court ordered release of CJP protesters who do not have a criminal past. "
        "'We never said anyone named in an FIR must stay jailed forever,' Das said today."
    )
    assert FEED_SUMMARY_WORD_MIN <= count_words(good) <= FEED_SUMMARY_WORD_LIMIT
    assert not needs_brief_rewrite(good, "LicensedSummary")


def test_clamp_context_line_max_eighteen():
    line = " ".join(f"x{i}" for i in range(25))
    out = clamp_context_line(line)
    assert count_words(out) == 18
