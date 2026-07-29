"""Outbound URL safety checks (SSRF guard for image/proxy fetches)."""

from __future__ import annotations

import ipaddress
import socket
from urllib.parse import urlparse

# Hostnames that resolve inside our compose network or local machine.
_BLOCKED_HOSTNAMES = {
    "localhost",
    "postgres",
    "redis",
    "api",
    "worker",
    "beat",
    "caddy",
    "metadata.google.internal",
    "metadata",
}


def _ip_is_blocked(ip: ipaddress.IPv4Address | ipaddress.IPv6Address) -> bool:
    return (
        ip.is_private
        or ip.is_loopback
        or ip.is_link_local
        or ip.is_reserved
        or ip.is_multicast
        or ip.is_unspecified
        or not ip.is_global
    )


def is_safe_outbound_url(url: str) -> bool:
    """Return True only for http(s) URLs that resolve to public addresses."""
    if not url or not isinstance(url, str):
        return False
    try:
        parsed = urlparse(url.strip())
    except Exception:
        return False

    if parsed.scheme not in {"http", "https"}:
        return False
    if parsed.username or parsed.password:
        return False

    host = (parsed.hostname or "").strip().lower()
    if not host or host in _BLOCKED_HOSTNAMES:
        return False
    if host.endswith(".local") or host.endswith(".internal"):
        return False

    # Literal IP in the URL — check without DNS.
    try:
        literal = ipaddress.ip_address(host)
        return not _ip_is_blocked(literal) and literal.is_global
    except ValueError:
        pass

    try:
        addrinfo = socket.getaddrinfo(host, None)
    except OSError:
        return False

    if not addrinfo:
        return False

    for info in addrinfo:
        raw = info[4][0]
        try:
            ip = ipaddress.ip_address(raw)
        except ValueError:
            return False
        if _ip_is_blocked(ip) or not ip.is_global:
            return False
    return True
