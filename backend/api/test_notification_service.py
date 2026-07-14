"""Unit tests for FCM topic sanitization and language soft-filter helpers."""

from notification_service import sanitize_fcm_topic


def test_sanitize_fcm_topic_spaces():
    assert sanitize_fcm_topic("Artificial Intelligence") == "Artificial_Intelligence"


def test_sanitize_fcm_topic_ampersand():
    assert sanitize_fcm_topic("Women & Safety") == "Women_Safety"


def test_sanitize_fcm_topic_empty():
    assert sanitize_fcm_topic("   ") == "general"


def test_sanitize_fcm_topic_breaking_passthrough():
    assert sanitize_fcm_topic("breaking") == "breaking"
