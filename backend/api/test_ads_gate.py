"""Tests for ads retention gate."""

from ads_gate import AD_OPS_CHECKLIST, D7_RETENTION_THRESHOLD, ads_enabled


def test_ad_ops_checklist_has_retention_gate():
    ids = {item["id"] for item in AD_OPS_CHECKLIST}
    assert "retention_gate" in ids
    assert "admob_or_gam" in ids
    assert D7_RETENTION_THRESHOLD == 0.20


def test_ads_enabled_force_flag(monkeypatch):
    monkeypatch.setenv("ADS_FORCE_ENABLE", "1")
    # Re-import force flag by calling module logic via ads_enabled with stub
    from unittest.mock import MagicMock, patch

    with patch("ads_gate.ADS_FORCE_ENABLE", True):
        with patch("ads_gate.compute_retention") as mock_ret:
            mock_ret.return_value = {
                "d1": {"cohortSize": 0, "returned": 0, "rate": None},
                "d7": {"cohortSize": 0, "returned": 0, "rate": None},
                "learnedEventsLast7d": 0,
                "adsThreshold": 0.2,
            }
            status = ads_enabled(MagicMock())
            assert status["enabled"] is True
            assert status["forceEnabled"] is True
