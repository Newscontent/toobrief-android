"""Tests for demoting recently seen feed articles."""

from types import SimpleNamespace

from feed_diversity import demote_seen_articles


def test_demote_seen_moves_ids_to_end():
    rows = [
        SimpleNamespace(id="a"),
        SimpleNamespace(id="b"),
        SimpleNamespace(id="c"),
        SimpleNamespace(id="d"),
    ]
    out = demote_seen_articles(rows, {"a", "c"})
    assert [r.id for r in out] == ["b", "d", "a", "c"]


def test_demote_seen_noop_when_empty():
    rows = [SimpleNamespace(id="a"), SimpleNamespace(id="b")]
    assert demote_seen_articles(rows, set()) is rows or [r.id for r in demote_seen_articles(rows, set())] == ["a", "b"]
