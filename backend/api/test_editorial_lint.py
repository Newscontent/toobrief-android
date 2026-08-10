"""Unit tests for editorial linting and RBAC helpers (no DB required)."""

from editorial_service import lint_draft, word_count
from admin_auth import ALL_ROLES, ROLE_EDITOR, ROLE_OWNER, require_role


def test_word_count_basic():
    assert word_count("one two three") == 3
    assert word_count("") == 0


def test_lint_requires_attribution_and_word_range():
    summary = " ".join(["word"] * 80)
    errors = lint_draft(
        headline="Valid headline for a news brief today",
        summary=summary,
        source_url="https://example.com/story",
        source_name="Example News",
        image_url="https://cdn.example.com/a.jpg",
        image_rights="uploaded",
    )
    assert errors == []

    short = lint_draft(
        headline="Too short",
        summary="only five words here now",
        source_url="not-a-url",
        source_name="",
        image_url=None,
        image_rights="uploaded",
    )
    assert any("at least" in e for e in short)
    assert any("sourceUrl" in e or "http" in e for e in short)
    assert any("Source name" in e for e in short)


def test_roles_include_newsroom_set():
    assert ROLE_OWNER in ALL_ROLES
    assert ROLE_EDITOR in ALL_ROLES
    assert "reviewer" in ALL_ROLES
    # Dependency factory returns a callable.
    dep = require_role(ROLE_OWNER, ROLE_EDITOR)
    assert callable(dep)
