"""Unit tests for FCM topic sanitization and payload helpers."""

from unittest.mock import MagicMock, patch

from notification_service import (
    _collapse_key_for,
    _message_envelope,
    sanitize_fcm_topic,
    send_fcm_prefer_devices,
    send_fcm_to_topic,
)


def test_sanitize_fcm_topic_spaces():
    assert sanitize_fcm_topic("Artificial Intelligence") == "Artificial_Intelligence"


def test_sanitize_fcm_topic_ampersand():
    assert sanitize_fcm_topic("Women & Safety") == "Women_Safety"


def test_sanitize_fcm_topic_empty():
    assert sanitize_fcm_topic("   ") == "general"


def test_sanitize_fcm_topic_breaking_passthrough():
    assert sanitize_fcm_topic("breaking") == "breaking"


def test_collapse_key_prefers_article_id():
    key = _collapse_key_for(
        {"notificationId": "42", "articleId": "abc"},
        "Headline",
    )
    assert key == "eyenewz-articleId-abc"


def test_collapse_key_honors_digest_override():
    key = _collapse_key_for(
        {"collapseKey": "eyenewz-digest", "articleId": "abc"},
        "Headline",
    )
    assert key == "eyenewz-digest"


def test_message_envelope_is_data_only_with_collapse_key():
    envelope = _message_envelope(
        title="J-K",
        body="Flash floods…",
        data={"notificationId": "99", "articleId": "abc123"},
        topic="breaking",
    )
    message = envelope["message"]
    assert "notification" not in message
    android = message["android"]
    assert android["collapse_key"] == "eyenewz-articleId-abc123"
    assert android["ttl"] == "3600s"
    assert android["priority"] == "high"
    assert message["data"]["title"] == "J-K"
    assert message["data"]["body"] == "Flash floods…"
    assert message["data"]["notificationId"] == "99"
    assert "collapseKey" not in message["data"]


def test_message_envelope_uses_digest_collapse_override():
    envelope = _message_envelope(
        title="Brief",
        body="Hook",
        data={
            "notificationId": "99",
            "articleId": "abc123",
            "collapseKey": "eyenewz-digest",
        },
        topic="breaking",
    )
    message = envelope["message"]
    assert message["android"]["collapse_key"] == "eyenewz-digest"
    assert "collapseKey" not in message["data"]


@patch("notification_service.send_fcm_to_topic", return_value=True)
@patch("notification_service.send_fcm_to_registered_devices", return_value=2)
def test_send_fcm_prefer_devices_skips_topic_when_devices_succeed(mock_devices, mock_topic):
    session = MagicMock()
    topic_sent, device_sent = send_fcm_prefer_devices(
        session, "breaking", "Title", "Body", {"notificationId": "1"}
    )
    assert topic_sent is False
    assert device_sent == 2
    mock_devices.assert_called_once()
    mock_topic.assert_not_called()


@patch("notification_service.send_fcm_to_topic", return_value=True)
@patch("notification_service.send_fcm_to_registered_devices", return_value=0)
def test_send_fcm_prefer_devices_falls_back_to_topic(mock_devices, mock_topic):
    session = MagicMock()
    topic_sent, device_sent = send_fcm_prefer_devices(
        session, "breaking", "Title", "Body", {"notificationId": "1"}
    )
    assert topic_sent is True
    assert device_sent == 0
    mock_topic.assert_called_once()


@patch("notification_service.FCM_ENABLED", True)
@patch("notification_service._load_service_account", return_value=None)
@patch("notification_service._project_id", return_value="")
@patch("notification_service.FCM_SERVER_KEY", "test-key")
@patch("notification_service.httpx.post")
def test_send_fcm_to_topic_legacy_is_data_only(mock_post, _mock_project, _mock_sa):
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
    assert body["to"] == "/topics/breaking"
    assert "notification" not in body
    assert body["collapse_key"] == "eyenewz-articleId-abc123"
    assert body["time_to_live"] == 3600
    assert body["data"]["title"] == "J-K"
    assert body["data"]["body"] == "Flash floods…"
    assert body["data"]["articleId"] == "abc123"
    assert body["data"]["imageUrl"] == "https://cdn.example/hero.jpg"


@patch("notification_service.FCM_ENABLED", True)
@patch("notification_service._get_access_token", return_value="ya29.test")
@patch(
    "notification_service._project_id",
    return_value="trusted-news-6748e",
)
@patch(
    "notification_service._load_service_account",
    return_value={
        "type": "service_account",
        "project_id": "trusted-news-6748e",
        "client_email": "sa@example.com",
        "private_key": "unused-in-test",
        "token_uri": "https://oauth2.googleapis.com/token",
    },
)
@patch("notification_service.httpx.post")
def test_send_fcm_to_topic_http_v1_is_data_only(
    mock_post, _mock_sa, _mock_project, _mock_token
):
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
    assert body["message"]["topic"] == "breaking"
    assert "notification" not in body["message"]
    assert body["message"]["android"]["collapse_key"] == "eyenewz-articleId-abc123"
    assert body["message"]["android"]["ttl"] == "3600s"
    assert body["message"]["data"]["title"] == "J-K"
    assert body["message"]["data"]["body"] == "Flash floods…"
    assert body["message"]["data"]["articleId"] == "abc123"
    assert body["message"]["data"]["imageUrl"] == "https://cdn.example/hero.jpg"
    assert mock_post.call_args.kwargs["headers"]["Authorization"] == "Bearer ya29.test"


def test_resolve_push_image_url_prefers_explicit_https():
    from notification_service import resolve_push_image_url
    from types import SimpleNamespace

    article = SimpleNamespace(
        id="a1",
        hosted_image_url="https://cdn.example/hosted.jpg",
        image_url="https://cdn.example/raw.jpg",
        thumbnail_url=None,
        poster_url=None,
    )
    assert (
        resolve_push_image_url(
            article=article,
            explicit_url="https://cdn.example/override.jpg",
        )
        == "https://cdn.example/override.jpg"
    )
    # Prefer JPEG/PNG publisher URL over hosted WebP-style assets when proxy is off.
    with patch("media_config.public_api_configured", return_value=False):
        assert resolve_push_image_url(article=article) == "https://cdn.example/raw.jpg"
    with patch("media_config.public_api_configured", return_value=True), patch(
        "media_config.article_image_public_url",
        return_value="https://api.example/v1/articles/a1/image?w=720&fmt=jpeg",
    ):
        assert (
            resolve_push_image_url(article=article)
            == "https://api.example/v1/articles/a1/image?w=720&fmt=jpeg"
        )
    assert resolve_push_image_url(explicit_url="not-a-url") is None
    assert (
        resolve_push_image_url(explicit_url="http://cdn.example/up.jpg")
        == "https://cdn.example/up.jpg"
    )


def test_article_already_notified_true():
    from notification_service import article_already_notified

    session = MagicMock()
    query = MagicMock()
    query.filter.return_value = query
    query.first.return_value = (1,)
    session.query.return_value = query
    assert article_already_notified(session, "abc") is True


def test_article_already_notified_blank_skips_query():
    from notification_service import article_already_notified

    session = MagicMock()
    assert article_already_notified(session, "  ") is False
    session.query.assert_not_called()
