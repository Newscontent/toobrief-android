"""Tests for breaking-news push dedup."""

from types import SimpleNamespace
from unittest.mock import MagicMock, patch

from breaking_news import maybe_notify_breaking_story


def _article(**kwargs):
    defaults = dict(
        id="art-1",
        publish_status="published",
        cluster_id="c1",
        published_at_epoch_millis=1_000_000_000_000,
        headline="Apache crash",
        summary="A helicopter crashed.",
        why_it_matters="",
    )
    defaults.update(kwargs)
    return SimpleNamespace(**defaults)


def _eligible_session() -> MagicMock:
    session = MagicMock()
    session.get.return_value = SimpleNamespace(source_count=3, trending_score=2.5)
    return session


@patch("breaking_news.now_ms", return_value=1_000_000_000_000 + 1_000)
@patch("breaking_news.article_already_notified", return_value=True)
@patch("breaking_news.send_fcm_prefer_devices")
@patch("breaking_news.queue_notification")
def test_skips_already_pushed_article(mock_queue, mock_prefer, _already, _now):
    maybe_notify_breaking_story(_eligible_session(), _article())
    mock_queue.assert_not_called()
    mock_prefer.assert_not_called()


@patch("breaking_news.now_ms", return_value=1_000_000_000_000 + 1_000)
@patch("breaking_news.article_already_notified", return_value=False)
@patch("breaking_news.check_send_allowed", return_value=(True, ""))
@patch("breaking_news.resolve_push_image_url", return_value=None)
@patch(
    "breaking_news.render_lane_push",
    return_value={
        "title": "Apache crash",
        "body": "A helicopter crashed.",
        "topic": "breaking",
        "lane": "breaking",
        "variant": "a",
    },
)
@patch("breaking_news.send_fcm_prefer_devices", return_value=(False, 2))
@patch("breaking_news.queue_notification")
def test_uses_prefer_devices(
    mock_queue,
    mock_prefer,
    _render,
    _resolve,
    _allowed,
    _already,
    _now,
):
    row = MagicMock()
    row.id = 7
    mock_queue.return_value = row
    session = _eligible_session()
    maybe_notify_breaking_story(session, _article())
    mock_prefer.assert_called_once()
    args = mock_prefer.call_args.args
    assert args[1] == "breaking"
    assert args[4]["articleId"] == "art-1"
    assert row.sent is True
