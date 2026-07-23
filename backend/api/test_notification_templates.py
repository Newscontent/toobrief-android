"""Tests for lane push templates and rate-limit helpers."""

from datetime import datetime
from unittest.mock import MagicMock, patch

from notification_service import check_send_allowed, is_quiet_hours
from notification_templates import list_lane_templates, render_lane_push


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


def test_render_lane_push_unknown_lane_falls_back_to_breaking():
    rendered = render_lane_push("nope", headline="Flash", summary="Body", variant="b")
    assert rendered["lane"] == "breaking"
    assert rendered["variant"] == "b"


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
