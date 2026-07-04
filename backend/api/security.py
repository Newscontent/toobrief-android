"""Production security helpers: CORS, optional API key, rate limiting, request logging."""
from __future__ import annotations

import logging
import os
import time
from collections import defaultdict
from threading import Lock
from typing import Callable

from fastapi import Request, Response
from starlette.middleware.base import BaseHTTPMiddleware
from starlette.responses import JSONResponse

logger = logging.getLogger("trusted_news")


def configure_logging() -> None:
    level_name = os.getenv("LOG_LEVEL", "INFO").upper()
    level = getattr(logging, level_name, logging.INFO)
    logging.basicConfig(
        level=level,
        format="%(asctime)s %(levelname)s %(name)s %(message)s",
    )


def allowed_origins() -> list[str]:
    raw = os.getenv("ALLOWED_ORIGINS", "*").strip()
    if not raw or raw == "*":
        return ["*"]
    return [origin.strip() for origin in raw.split(",") if origin.strip()]


class ApiKeyMiddleware(BaseHTTPMiddleware):
    """Optional shared secret via X-API-Key header (skipped for /health)."""

    def __init__(self, app, api_key: str | None) -> None:
        super().__init__(app)
        self.api_key = api_key

    async def dispatch(self, request: Request, call_next: Callable) -> Response:
        if not self.api_key or request.url.path == "/health":
            return await call_next(request)
        provided = request.headers.get("X-API-Key")
        if provided != self.api_key:
            return JSONResponse(status_code=401, content={"detail": "Invalid API key"})
        return await call_next(request)


class RateLimitMiddleware(BaseHTTPMiddleware):
    """Per-IP fixed window rate limit (thread-safe, restart-persistent within process)."""

    def __init__(self, app, limit_per_minute: int) -> None:
        super().__init__(app)
        self.limit = max(limit_per_minute, 0)
        self._counts: dict[str, list[float]] = defaultdict(list)
        self._lock = Lock()

    async def dispatch(self, request: Request, call_next: Callable) -> Response:
        if self.limit <= 0 or request.url.path == "/health":
            return await call_next(request)

        client_ip = request.client.host if request.client else "unknown"
        now = time.time()
        window_start = now - 60.0

        with self._lock:
            hits = [t for t in self._counts[client_ip] if t >= window_start]
            if len(hits) >= self.limit:
                return JSONResponse(
                    status_code=429,
                    content={"detail": "Rate limit exceeded"},
                )
            hits.append(now)
            self._counts[client_ip] = hits

        return await call_next(request)


class RequestLogMiddleware(BaseHTTPMiddleware):
    """Logs method, path, status code, and elapsed ms for every request."""

    async def dispatch(self, request: Request, call_next: Callable) -> Response:
        started = time.time()
        response = await call_next(request)
        elapsed_ms = int((time.time() - started) * 1000)
        logger.info(
            "%s %s -> %s (%sms)",
            request.method,
            request.url.path,
            response.status_code,
            elapsed_ms,
        )
        return response
