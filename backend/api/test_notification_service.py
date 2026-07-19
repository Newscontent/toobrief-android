"""Unit tests for FCM topic sanitization and data-only payload helpers."""

from unittest.mock import MagicMock, patch

from notification_service import sanitize_fcm_topic, send_fcm_to_topic


def test_sanitize_fcm_topic_spaces():
    assert sanitize_fcm_topic("Artificial Intelligence") == "Artificial_Intelligence"


def test_sanitize_fcm_topic_ampersand():
    assert sanitize_fcm_topic("Women & Safety") == "Women_Safety"


def test_sanitize_fcm_topic_empty():
    assert sanitize_fcm_topic("   ") == "general"


def test_sanitize_fcm_topic_breaking_passthrough():
    assert sanitize_fcm_topic("breaking") == "breaking"


@patch("notification_service.FCM_ENABLED", True)
@patch("notification_service.FCM_SERVER_KEY", "test-key")
@patch("notification_service.httpx.post")
def test_send_fcm_to_topic_is_data_only(mock_post):
    mock_response = MagicMock()
    mock_response.raise_for_status = MagicMock()
    mock_post.return_value = mock_response

    assert send_fcm_to_topic(
        "breaking",
        "J-K",
        "Flash floods…",
        {
            "articleId": "abc123",
            "imageUrl": "https://cdn.example/hero.jpg",
        },
    )

    payload = mock_post.call_args.kwargs["content"]
    import json

    body = json.loads(payload)
    assert "notification" not in body
    assert body["to"] == "/topics/breaking"
    assert body["data"]["title"] == "J-K"
    assert body["data"]["body"] == "Flash floods…"
    assert body["data"]["articleId"] == "abc123"
    assert body["data"]["imageUrl"] == "https://cdn.example/hero.jpg"
