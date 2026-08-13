"""Tests for interval-based push digests."""

from __future__ import annotations

from datetime import datetime, timezone, timedelta
from unittest.mock import MagicMock, patch

from push_digest_service import (
    default_push_digest_settings,
    interval_bucket,
    normalize_push_digest_settings,
    send_interval_digest,
)

_IST = timezone(timedelta(hours=5, minutes=30))


def test_default_settings_use_interval_mode():
    settings = default_push_digest_settings()
    assert settings["mode"] == "interval"
    assert settings["intervalMinutes"] == 30
    assert settings["enabled"] is True


def test_normalize_legacy_slots_without_mode():
    raw = {
        "enabled": True,
        "pushesPerDay": 3,
        "slots": [
            {"id": "s1", "timeIst": "09:00", "heading": "Morning", "lane": "exam"},
        ],
    }
    settings = normalize_push_digest_settings(raw)
    assert settings["mode"] == "slots"


def test_interval_bucket_half_hour():
    now = datetime(2026, 7, 27, 10, 15, tzinfo=_IST)
    assert interval_bucket(now, 30) == 20


def _interval_settings() -> dict:
    return {
        "enabled": True,
        "mode": "interval",
        "intervalMinutes": 30,
        "intervalHeading": "Mind Fuel",
        "intervalLane": "exam",
        "lastIntervalSentEpochMillis": 0,
    }


def _claiming_session(row_id: int) -> MagicMock:
    session = MagicMock()
    query = MagicMock()
    query.filter.return_value = query
    query.order_by.return_value = query
    query.first.return_value = (row_id,)
    session.query.return_value = query
    return session


@patch("push_digest_service.send_fcm_prefer_devices", return_value=(False, 3))
@patch("push_digest_service.resolve_push_image_url", return_value="https://img.test/a.jpg")
@patch("push_digest_service.queue_notification")
@patch("push_digest_service.pick_digest_article")
@patch("push_digest_service.get_push_digest_settings")
@patch("push_digest_service.interval_sent_for_bucket", return_value=False)
@patch("push_digest_service._persist_last_interval_sent")
def test_send_interval_digest_honors_quiet_hours(
    _persist,
    _sent_bucket,
    mock_get_settings,
    mock_pick_article,
    mock_queue,
    _resolve,
    mock_prefer,
):
    mock_get_settings.return_value = _interval_settings()
    session = MagicMock()
    with patch(
        "push_digest_service.check_send_allowed",
        return_value=(False, "quiet_hours"),
    ) as mock_allowed:
        result = send_interval_digest(session, force=False)

    mock_allowed.assert_called_once_with(
        session,
        skip_daily_cap=False,
        skip_quiet_hours=False,
    )
    mock_pick_article.assert_not_called()
    mock_queue.assert_not_called()
    mock_prefer.assert_not_called()
    assert result["sent"] is False
    assert result["reason"] == "quiet_hours"


@patch("push_digest_service.send_fcm_prefer_devices", return_value=(False, 3))
@patch("push_digest_service.resolve_push_image_url", return_value="https://img.test/a.jpg")
@patch("push_digest_service.queue_notification")
@patch("push_digest_service.pick_digest_article")
@patch("push_digest_service.get_push_digest_settings")
@patch("push_digest_service.interval_sent_for_bucket", return_value=False)
@patch("push_digest_service._persist_last_interval_sent")
def test_send_interval_digest_when_allowed(
    _persist,
    _sent_bucket,
    mock_get_settings,
    mock_pick_article,
    mock_queue,
    _resolve,
    mock_prefer,
):
    article = MagicMock()
    article.id = "a1"
    article.headline = "Test headline"
    article.summary = "Summary"
    article.why_it_matters = None
    mock_pick_article.return_value = article

    row = MagicMock()
    row.id = 99
    mock_queue.return_value = row
    mock_get_settings.return_value = _interval_settings()

    session = _claiming_session(99)
    with patch(
        "push_digest_service.check_send_allowed",
        return_value=(True, ""),
    ) as mock_allowed:
        result = send_interval_digest(session, force=False)

    mock_allowed.assert_called_once_with(
        session,
        skip_daily_cap=False,
        skip_quiet_hours=False,
    )
    mock_pick_article.assert_called_once()
    assert mock_pick_article.call_args.kwargs.get("require_unpushed") is True
    mock_prefer.assert_called_once()
    fcm_data = mock_prefer.call_args.args[4]
    assert fcm_data["collapseKey"] == "eyenewz-digest"
    assert result["sent"] is True
    assert result["mode"] == "interval"
    assert result["topicSent"] is False
    assert result["deviceSent"] == 3


@patch("push_digest_service.send_fcm_prefer_devices", return_value=(True, 0))
@patch("push_digest_service.resolve_push_image_url", return_value=None)
@patch("push_digest_service.queue_notification")
@patch("push_digest_service.pick_digest_article")
@patch("push_digest_service.get_push_digest_settings")
@patch("push_digest_service.interval_sent_for_bucket", return_value=False)
@patch("push_digest_service._persist_last_interval_sent")
def test_send_interval_digest_topic_fallback_when_no_devices(
    _persist,
    _sent_bucket,
    mock_get_settings,
    mock_pick_article,
    mock_queue,
    _resolve,
    mock_prefer,
):
    article = MagicMock()
    article.id = "a2"
    article.headline = "Topic fallback"
    article.summary = "Summary"
    article.why_it_matters = None
    mock_pick_article.return_value = article
    row = MagicMock()
    row.id = 100
    mock_queue.return_value = row
    mock_get_settings.return_value = _interval_settings()
    session = _claiming_session(100)
    with patch(
        "push_digest_service.check_send_allowed",
        return_value=(True, None),
    ):
        result = send_interval_digest(session, force=False)
    assert result["sent"] is True
    assert result["topicSent"] is True
    assert result["deviceSent"] == 0
    mock_prefer.assert_called_once()


@patch("push_digest_service.send_fcm_prefer_devices", return_value=(False, 3))
@patch("push_digest_service.resolve_push_image_url", return_value="https://img.test/a.jpg")
@patch("push_digest_service.queue_notification")
@patch("push_digest_service.pick_digest_article")
@patch("push_digest_service.get_push_digest_settings")
@patch("push_digest_service.interval_sent_for_bucket", return_value=False)
@patch("push_digest_service._persist_last_interval_sent")
def test_send_interval_digest_skips_when_variant_already_claimed(
    _persist,
    _sent_bucket,
    mock_get_settings,
    mock_pick_article,
    mock_queue,
    _resolve,
    mock_prefer,
):
    article = MagicMock()
    article.id = "a3"
    article.headline = "Already claimed"
    article.summary = "Summary"
    article.why_it_matters = None
    mock_pick_article.return_value = article
    row = MagicMock()
    row.id = 102
    mock_queue.return_value = row
    mock_get_settings.return_value = _interval_settings()
    session = _claiming_session(101)
    with patch(
        "push_digest_service.check_send_allowed",
        return_value=(True, ""),
    ):
        result = send_interval_digest(session, force=False)
    mock_prefer.assert_not_called()
    assert result["sent"] is False
    assert result["reason"] == "already_sent"


def test_pick_digest_skips_when_require_unpushed_and_none():
    from push_digest_service import pick_digest_article

    session = MagicMock()
    # Empty candidate list via query chain
    query = MagicMock()
    query.filter.return_value = query
    query.order_by.return_value = query
    query.limit.return_value = query
    query.all.return_value = []
    session.query.return_value = query

    with patch("push_digest_service._pushed_article_ids", return_value=set()):
        result = pick_digest_article(session, require_unpushed=True)
    assert result is None


def test_interval_sent_for_bucket_counts_queued_rows():
    from push_digest_service import interval_sent_for_bucket

    session = MagicMock()
    query = MagicMock()
    query.filter.return_value = query
    query.first.return_value = (5,)
    session.query.return_value = query
    assert interval_sent_for_bucket(session, day="2026-08-13", bucket=16) is True

