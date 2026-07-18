"""Tests for RSS content language detection / English-feed gating."""

from content_language import detect_content_language


def test_nasa_spanish_release_is_detected():
    text = (
        "La NASA invita a los medios de comunicación al lanzamiento del telescopio "
        "espacial Roman. Read this release in English here. Ya está abierto el plazo "
        "de acreditación de los medios de comunicación."
    )
    assert detect_content_language(text, "en") == "es"


def test_english_headline_stays_english():
    text = (
        "NASA invites media to the Roman Space Telescope launch. "
        "Accreditation is now open for journalists covering the mission."
    )
    assert detect_content_language(text, "en") == "en"
