"""Production security helpers: CORS, API key compare, client IP, rate limiting."""

from __future__ import annotations

import json
import logging
import os
import secrets
import time
from collections import defaultdict
from pathlib import Path
from threading import Lock
from typing import Callable

from fastapi import Request, Response
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.responses import JSONResponse

logger = logging.getLogger("trusted_news")

# #region agent log
_AGENT_LOG_PATH = Path(__file__).resolve().parents[2] / "debug-7a9fd6.log"


def _agent_log(
    hypothesis_id: str,
    location: str,
    message: str,
    data: dict,
    run_id: str = "pre-fix",
) -> None:
    try:
        payload = {
            "sessionId": "7a9fd6",
            "runId": run_id,
            "hypothesisId": hypothesis_id,
            "location": location,
            "message": message,
            "data": data,
            "timestamp": int(time.time() * 1000),
        }
        with _AGENT_LOG_PATH.open("a", encoding="utf-8") as handle:
            handle.write(json.dumps(payload, ensure_ascii=True) + "\n")
    except Exception:
        pass


# #endregion


def configure_logging() -> None:
    level_name = os.getenv("LOG_LEVEL", "INFO").upper()
    level = getattr(logging, level_name, logging.INFO)
    logging.basicConfig(
        level=level,
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )


def api_docs_enabled() -> bool:
    return os.getenv("ENABLE_API_DOCS", "false").lower() in {"1", "true", "yes"}


def allowed_origins() -> list[str]:
    raw = os.getenv("ALLOWED_ORIGINS", "*").strip()
    if not raw or raw == "*":
        return ["*"]
    return [origin.strip() for origin in raw.split(",") if origin.strip()]


def cors_allow_credentials(origins: list[str]) -> bool:
    """Browsers reject Access-Control-Allow-Origin: * with credentials."""
    return bool(origins) and origins != ["*"] and "*" not in origins


def trust_proxy_headers() -> bool:
    return os.getenv("TRUST_PROXY_HEADERS", "true").lower() in {"1", "true", "yes"}


def client_ip(request: Request) -> str:
    """Best-effort client IP; honor X-Forwarded-For only when behind a trusted proxy."""
    if trust_proxy_headers():
        forwarded = (request.headers.get("X-Forwarded-For") or "").strip()
        if forwarded:
            # Left-most is the original client when Caddy appends hops.
            first = forwarded.split(",")[0].strip()
            if first:
                return first
        real_ip = (request.headers.get("X-Real-IP") or "").strip()
        if real_ip:
            return real_ip
    return request.client.host if request.client else "unknown"


def api_keys_match(provided: str | None, expected: str | None) -> bool:
    """Constant-time compare for shared API keys."""
    if not expected:
        return False
    return secrets.compare_digest(provided or "", expected)


class ApiKeyMiddleware(BaseHTTPMiddleware):
    """Optional shared secret via X-API-Key header (skipped for /health)."""

    def __init__(self, app, api_key: str | None) -> None:
        super().__init__(app)
        self.api_key = api_key

    async def dispatch(self, request: Request, call_next: Callable) -> Response:
        if not self.api_key or request.url.path == "/health":
            return await call_next(request)
        provided = request.headers.get("X-API-Key")
        if not api_keys_match(provided, self.api_key):
            return JSONResponse(status_code=401, content={"detail": "Invalid API key"})
        return await call_next(request)


class RateLimitMiddleware(BaseHTTPMiddleware):
    """Per-IP fixed window rate limit."""

    def __init__(self, app, limit_per_minute: int) -> None:
        super().__init__(app)
        self.limit = max(limit_per_minute, 0)
        self._counts: dict[str, list[float]] = defaultdict(list)
        self._lock = Lock()

    async def dispatch(self, request: Request, call_next: Callable) -> Response:
        if self.limit <= 0 or request.url.path == "/health":
            return await call_next(request)

        ip = client_ip(request)
        now = time.time()
        window_start = now - 60.0

        with self._lock:
            hits = [t for t in self._counts[ip] if t >= window_start]
            if len(hits) >= self.limit:
                return JSONResponse(
                    status_code=429,
                    content={"detail": "Rate limit exceeded"},
                )
            hits.append(now)
            self._counts[ip] = hits

        return await call_next(request)
