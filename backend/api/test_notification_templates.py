"""Tests for lane push templates and rate-limit helpers."""

from datetime import datetime
from unittest.mock import MagicMock, patch

from notification_service import check_send_allowed, is_quiet_hours
from notification_templates import (
    DEFAULT_PUSH_CTA,
    TOI_BODY_LIMIT,
    TOI_TITLE_LIMIT,
    _clip,
    format_toi_push_copy,
    list_lane_templates,
    render_lane_push,
)


def test_list_lane_templates_includes_exam_ai_civic():
    ids = {item["id"] for item in list_lane_templates()}
    assert {"exam", "ai", "civic", "breaking"} <= ids


def test_render_lane_push_respects_variant_a():
    rendered = render_lane_push(
        "exam",
        headline="UPSC notifies new calendar",
        summary="Commission released dates for prelims.",
        why_it_matters="Revision pack material",
        variant="a",
    )
    assert rendered["lane"] == "exam"
    assert rendered["variant"] == "a"
    assert rendered["topic"] == "Exam_Current_Affairs"
    assert rendered["title"]
    assert rendered["body"]
    assert len(rendered["title"]) <= TOI_TITLE_LIMIT
    assert len(rendered["body"]) <= TOI_BODY_LIMIT


def test_render_lane_push_unknown_lane_falls_back_to_breaking():
    rendered = render_lane_push("nope", headline="Flash", summary="Body", variant="b")
    assert rendered["lane"] == "breaking"
    assert rendered["variant"] == "b"


def test_format_toi_push_copy_keeps_full_headline_and_short_body():
    long_headline = (
        "Delhi To Noida Airport Bus Service Soon: Route, Stops, Launch Date - All Details"
    )
    summary = (
        "The Delhi government intends to launch direct bus services to the Noida "
        "International Airport with multiple stops across the city."
    )
    copy = format_toi_push_copy(long_headline, summary=summary)
    assert copy["title"] == long_headline
    assert len(copy["title"]) > 42
    assert len(copy["title"]) <= TOI_TITLE_LIMIT
    assert "…" not in copy["title"]
    assert copy["body"] == DEFAULT_PUSH_CTA
    assert len(copy["body"]) <= TOI_BODY_LIMIT
    assert "Delhi government" not in copy["body"]


def test_format_toi_push_copy_uses_short_why_when_it_fits():
    copy = format_toi_push_copy(
        "UK drought warning expands",
        summary="A long descriptive summary that must not appear in the tray body.",
        why="Drought risk rising",
    )
    assert copy["title"] == "UK drought warning expands"
    assert copy["body"] == "Drought risk rising"


def test_format_toi_push_copy_word_boundary_clip():
    text = "alpha bravo charlie delta echo foxtrot golf hotel india juliet"
    clipped = _clip(text, 28)
    assert clipped.endswith("…")
    # Last visible token should be a full word from the source.
    last = clipped[:-1].rstrip()
    assert last.split()[-1] in text.split()


def test_render_lane_push_prefers_full_headline_over_prefix_templates():
    headline = (
        "More areas of UK likely to move into drought status after dry spring"
    )
    rendered = render_lane_push(
        "breaking",
        headline=headline,
        summary="With no significant rain forecast in the coming week, more areas...",
        variant="a",
    )
    assert rendered["title"] == headline
    assert rendered["body"] == DEFAULT_PUSH_CTA
    assert len(rendered["title"]) > 42


def test_is_quiet_hours_wraps_midnight():
    with patch("notification_service.NOTIFICATION_QUIET_HOURS", True):
        with patch("notification_service.NOTIFICATION_QUIET_START_HOUR", 22):
            with patch("notification_service.NOTIFICATION_QUIET_END_HOUR", 7):
                assert is_quiet_hours(datetime(2026, 7, 21, 23, 0, 0))
                assert is_quiet_hours(datetime(2026, 7, 22, 3, 0, 0))
                assert not is_quiet_hours(datetime(2026, 7, 21, 12, 0, 0))


def test_check_send_allowed_blocks_quiet_hours():
    session = MagicMock()
    with patch("notification_service.is_quiet_hours", return_value=True):
        allowed, reason = check_send_allowed(session)
        assert allowed is False
        assert reason == "quiet_hours"
