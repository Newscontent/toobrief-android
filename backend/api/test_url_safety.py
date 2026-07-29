"""Unit tests for outbound URL SSRF guard and security helpers."""

from __future__ import annotations

import os
import unittest
from unittest.mock import patch

from security import api_docs_enabled, api_keys_match, cors_allow_credentials
from url_safety import is_safe_outbound_url


class UrlSafetyTests(unittest.TestCase):
    def test_blocks_private_literals(self):
        self.assertFalse(is_safe_outbound_url("http://127.0.0.1/img.png"))
        self.assertFalse(is_safe_outbound_url("http://10.0.0.5/x"))
        self.assertFalse(is_safe_outbound_url("http://192.168.1.1/x"))
        self.assertFalse(is_safe_outbound_url("http://169.254.169.254/latest"))

    def test_blocks_local_hostnames(self):
        self.assertFalse(is_safe_outbound_url("http://localhost/img.png"))
        self.assertFalse(is_safe_outbound_url("http://redis/"))
        self.assertFalse(is_safe_outbound_url("http://postgres:5432/"))

    def test_blocks_non_http(self):
        self.assertFalse(is_safe_outbound_url("file:///etc/passwd"))
        self.assertFalse(is_safe_outbound_url("ftp://example.com/a"))
        self.assertFalse(is_safe_outbound_url(""))

    def test_allows_public_https(self):
        # Use a literal public IP that is global to avoid flaky DNS in CI.
        with patch("url_safety.socket.getaddrinfo") as mock_gai:
            mock_gai.return_value = [
                (None, None, None, None, ("93.184.216.34", 0)),
            ]
            self.assertTrue(is_safe_outbound_url("https://example.com/hero.jpg"))

    def test_blocks_dns_to_private(self):
        with patch("url_safety.socket.getaddrinfo") as mock_gai:
            mock_gai.return_value = [
                (None, None, None, None, ("10.1.2.3", 0)),
            ]
            self.assertFalse(is_safe_outbound_url("https://evil.example/steal"))


class SecurityHelperTests(unittest.TestCase):
    def test_api_keys_match(self):
        self.assertTrue(api_keys_match("abc", "abc"))
        self.assertFalse(api_keys_match("abc", "abd"))
        self.assertFalse(api_keys_match("abc", ""))
        self.assertFalse(api_keys_match(None, "abc"))

    def test_cors_credentials_disabled_for_wildcard(self):
        self.assertFalse(cors_allow_credentials(["*"]))
        self.assertTrue(
            cors_allow_credentials(["https://eyenewz.com", "https://admin.eyenewz.com"])
        )

    def test_api_docs_default_off(self):
        with patch.dict(os.environ, {"ENABLE_API_DOCS": ""}, clear=False):
            os.environ.pop("ENABLE_API_DOCS", None)
            self.assertFalse(api_docs_enabled())
        with patch.dict(os.environ, {"ENABLE_API_DOCS": "true"}):
            self.assertTrue(api_docs_enabled())


if __name__ == "__main__":
    unittest.main()
