"""Unit tests for provider rate-limit cooldown helpers."""

from __future__ import annotations

import httpx

from ingest import ProviderRateLimited, _looks_like_rate_limit, _provider_response_ok
from provider_cooldown import (
    clear_provider_cooldown,
    is_provider_on_cooldown,
    set_provider_cooldown,
)


def test_set_and_clear_memory_cooldown(monkeypatch):
    # Force Redis miss so we exercise in-process fallback.
    monkeypatch.setattr("provider_cooldown._redis", lambda: None)
    clear_provider_cooldown("newsdata")
    assert not is_provider_on_cooldown("newsdata")
    set_provider_cooldown("newsdata", 120)
    assert is_provider_on_cooldown("newsdata")
    clear_provider_cooldown("newsdata")
    assert not is_provider_on_cooldown("newsdata")


def test_provider_response_ok_raises_on_429(monkeypatch):
    monkeypatch.setattr("provider_cooldown._redis", lambda: None)
    clear_provider_cooldown("gnews")
    request = httpx.Request("GET", "https://example.com")
    response = httpx.Response(429, headers={"Retry-After": "90"}, request=request)
    try:
        _provider_response_ok(response, "gnews")
        assert False, "expected ProviderRateLimited"
    except ProviderRateLimited as exc:
        assert exc.provider == "gnews"
        assert exc.retry_after_seconds == 90
    assert is_provider_on_cooldown("gnews")
    clear_provider_cooldown("gnews")


def test_looks_like_rate_limit():
    assert _looks_like_rate_limit(ProviderRateLimited("x", 60))
    assert _looks_like_rate_limit(RuntimeError("HTTP 429 Too Many Requests"))
    assert not _looks_like_rate_limit(RuntimeError("connection reset"))
