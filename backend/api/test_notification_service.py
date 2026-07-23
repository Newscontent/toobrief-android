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
@patch("notification_service._load_service_account", return_value=None)
@patch("notification_service._project_id", return_value="")
@patch("notification_service.FCM_SERVER_KEY", "test-key")
@patch("notification_service.httpx.post")
def test_send_fcm_to_topic_legacy_is_data_only(mock_post):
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
    assert body["notification"]["title"] == "J-K"
    assert body["notification"]["body"] == "Flash floods…"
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
def test_send_fcm_to_topic_http_v1_is_data_only(mock_post):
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
    assert body["message"]["notification"]["title"] == "J-K"
    assert body["message"]["notification"]["body"] == "Flash floods…"
    assert body["message"]["notification"]["image"] == "https://cdn.example/hero.jpg"
    assert body["message"]["data"]["articleId"] == "abc123"
    assert body["message"]["data"]["imageUrl"] == "https://cdn.example/hero.jpg"
    assert mock_post.call_args.kwargs["headers"]["Authorization"] == "Bearer ya29.test"


def test_resolve_push_image_url_prefers_explicit_https():
    from notification_service import resolve_push_image_url
    from types import SimpleNamespace
    from unittest.mock import patch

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
    assert resolve_push_image_url(article=article) == "https://cdn.example/hosted.jpg"
    article.hosted_image_url = None
    with patch("media_config.public_api_configured", return_value=False):
        assert resolve_push_image_url(article=article) == "https://cdn.example/raw.jpg"
    with patch("media_config.public_api_configured", return_value=True), patch(
        "media_config.article_image_public_url",
        return_value="https://api.example/v1/articles/a1/image?w=720",
    ):
        assert (
            resolve_push_image_url(article=article)
            == "https://api.example/v1/articles/a1/image?w=720"
        )
    assert resolve_push_image_url(explicit_url="not-a-url") is None
    assert (
        resolve_push_image_url(explicit_url="http://cdn.example/up.jpg")
        == "https://cdn.example/up.jpg"
    )
