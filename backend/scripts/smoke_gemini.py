#!/usr/bin/env python3
"""Smoke-test Gemini from backend/.env (does not print the API key)."""

from __future__ import annotations

import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path


def _load_dotenv(path: Path) -> None:
    if not path.is_file():
        return
    for line in path.read_text().splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        os.environ.setdefault(key.strip(), value.strip().strip('"').strip("'"))


def main() -> int:
    backend_root = Path(__file__).resolve().parents[1]
    _load_dotenv(backend_root / ".env")

    api_key = os.getenv("GEMINI_API_KEY", "").strip()
    model = os.getenv("GEMINI_AI_MODEL", "gemini-flash-latest").strip()
    if not api_key:
        print("FAIL: GEMINI_API_KEY is empty in backend/.env")
        return 1

    query = urllib.parse.urlencode({"key": api_key})
    url = (
        "https://generativelanguage.googleapis.com/v1beta/models/"
        f"{model}:generateContent?{query}"
    )
    body = json.dumps(
        {
            "contents": [
                {
                    "parts": [
                        {
                            "text": (
                                "Return JSON only: "
                                '{"ok": true, "summary": "one short sentence"}'
                            )
                        }
                    ]
                }
            ]
        }
    ).encode("utf-8")
    request = urllib.request.Request(
        url,
        data=body,
        headers={"Content-Type": "application/json"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(request, timeout=45) as response:
            status = response.getcode()
    except urllib.error.HTTPError as exc:
        status = exc.code
    except Exception as exc:
        print(f"FAIL: request error ({type(exc).__name__})")
        return 1

    print(f"http_status={status}")
    print(f"model={model}")
    if status == 200:
        print("OK: Gemini API is working")
        return 0
    print(f"FAIL: Gemini returned HTTP {status}")
    return 1


if __name__ == "__main__":
    sys.exit(main())
