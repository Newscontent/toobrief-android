"""Respect robots.txt before fetching publisher article pages."""

from __future__ import annotations

import re
import time
from functools import lru_cache
from typing import Optional
from urllib.parse import urlparse
from urllib.robotparser import RobotFileParser

import httpx

EYENEWZ_BOT_UA = "EyeNewzBot/1.0 (+https://eyenewz.com)"

_CACHE_TTL_SECONDS = 3600
_cache: dict[str, tuple[float, RobotFileParser]] = {}


def _robots_url(page_url: str) -> Optional[str]:
    parsed = urlparse(page_url)
    if parsed.scheme not in {"http", "https"} or not parsed.netloc:
        return None
    return f"{parsed.scheme}://{parsed.netloc}/robots.txt"


def _load_parser(client: httpx.Client, robots_url: str) -> RobotFileParser:
    now = time.time()
    cached = _cache.get(robots_url)
    if cached and now - cached[0] < _CACHE_TTL_SECONDS:
        return cached[1]

    parser = RobotFileParser()
    parser.parse([])
    try:
        response = client.get(
            robots_url,
            headers={"User-Agent": EYENEWZ_BOT_UA, "Accept": "text/plain"},
            timeout=8.0,
        )
        if response.status_code == 200 and response.text.strip():
            parser.parse(response.text.splitlines())
    except Exception:
        pass

    _cache[robots_url] = (now, parser)
    return parser


def may_fetch_page(client: httpx.Client, page_url: str) -> bool:
    """Return False when robots.txt disallows EyeNewzBot on this URL."""
    robots_url = _robots_url(page_url)
    if robots_url is None:
        return False
    parser = _load_parser(client, robots_url)
    return parser.can_fetch(EYENEWZ_BOT_UA, page_url)
