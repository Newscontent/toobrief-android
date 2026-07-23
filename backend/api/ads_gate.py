"""Retention metrics and native-ad gate (D7 learned-streak retention > 20%)."""

from __future__ import annotations

import os
import time
from typing import Any

from sqlalchemy import func
from sqlalchemy.orm import Session

from models import DeviceTokenRow, UserEventRow

D7_RETENTION_THRESHOLD = float(os.getenv("ADS_D7_RETENTION_THRESHOLD", "0.20"))
ADS_FORCE_ENABLE = os.getenv("ADS_FORCE_ENABLE", "").strip().lower() in {
    "1",
    "true",
    "yes",
}


def _device_created_col():
    return func.coalesce(
        DeviceTokenRow.created_at_epoch_millis,
        DeviceTokenRow.updated_at_epoch_millis,
    )


def _ms(*, days: int = 0, hours: int = 0) -> int:
    return int(time.time() * 1000) - (days * 86_400_000) - (hours * 3_600_000)


def compute_retention(session: Session) -> dict[str, Any]:
    """Cohort retention using device first-seen + later engagement events.

    D1: devices created 1–2 days ago that had any event yesterday-or-later.
    D7: devices created 7–8 days ago that had any event on/after day 7.
    Prefer `learned` events when present; fall back to any engagement event.
    """
    now = int(time.time() * 1000)
    created = _device_created_col()

    def _cohort(start_offset_days: int, end_offset_days: int, return_after_days: int):
        cohort_start = now - end_offset_days * 86_400_000
        cohort_end = now - start_offset_days * 86_400_000
        return_after = now - (end_offset_days - return_after_days) * 86_400_000
        # Devices first seen in [cohort_start, cohort_end)
        device_ids = [
            row[0]
            for row in session.query(DeviceTokenRow.device_id)
            .filter(created >= cohort_start, created < cohort_end)
            .all()
        ]
        cohort_size = len(device_ids)
        if cohort_size == 0:
            return {
                "cohortSize": 0,
                "returned": 0,
                "rate": None,
            }
        # Prefer learned; else any non-anonymous event
        returned = (
            session.query(func.count(func.distinct(UserEventRow.device_id)))
            .filter(UserEventRow.device_id.in_(device_ids))
            .filter(UserEventRow.recorded_at_epoch_millis >= return_after)
            .filter(
                UserEventRow.event_type.in_(
                    ["learned", "view", "share", "bookmark", "push_open"]
                )
            )
            .scalar()
            or 0
        )
        rate = round(returned / cohort_size, 4)
        return {
            "cohortSize": cohort_size,
            "returned": int(returned),
            "rate": rate,
        }

    d1 = _cohort(1, 2, 1)
    d7 = _cohort(7, 8, 7)
    learned_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "learned")
        .filter(UserEventRow.recorded_at_epoch_millis >= _ms(days=7))
        .scalar()
        or 0
    )
    return {
        "d1": d1,
        "d7": d7,
        "learnedEventsLast7d": int(learned_7d),
        "adsThreshold": D7_RETENTION_THRESHOLD,
    }


def ads_enabled(session: Session) -> dict[str, Any]:
    retention = compute_retention(session)
    d7_rate = retention["d7"].get("rate")
    meets = d7_rate is not None and d7_rate >= D7_RETENTION_THRESHOLD
    enabled = ADS_FORCE_ENABLE or meets
    week_ago = _ms(days=7)
    ad_impressions_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "ad_impression")
        .filter(UserEventRow.recorded_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    ad_clicks_7d = (
        session.query(func.count(UserEventRow.id))
        .filter(UserEventRow.event_type == "ad_click")
        .filter(UserEventRow.recorded_at_epoch_millis >= week_ago)
        .scalar()
        or 0
    )
    ctr = None
    if ad_impressions_7d > 0:
        ctr = round(float(ad_clicks_7d) / float(ad_impressions_7d), 4)
    return {
        "enabled": bool(enabled),
        "forceEnabled": ADS_FORCE_ENABLE,
        "meetsThreshold": bool(meets),
        "d7Retention": d7_rate,
        "d1Retention": retention["d1"].get("rate"),
        "threshold": D7_RETENTION_THRESHOLD,
        "retention": retention,
        "checklist": AD_OPS_CHECKLIST,
        "adImpressions7d": int(ad_impressions_7d),
        "adClicks7d": int(ad_clicks_7d),
        "adCtr7d": ctr,
        "warning": (
            "D7 below threshold — pause or reduce ad frequency if retention drops >3 pts after enable."
            if enabled and not meets and ADS_FORCE_ENABLE
            else (
                "Retention below ads gate — keep ads closed."
                if not enabled
                else None
            )
        ),
    }


AD_OPS_CHECKLIST = [
    {
        "id": "retention_gate",
        "label": "D7 retention ≥ 20% (or ADS_FORCE_ENABLE)",
        "required": True,
    },
    {
        "id": "admob_or_gam",
        "label": "AdMob / Google Ad Manager account + app unit IDs",
        "required": True,
    },
    {
        "id": "native_feed_slot",
        "label": "Native in-feed creative slot every N cards (QA creatives)",
        "required": True,
    },
    {
        "id": "trafficking_qa",
        "label": "Trafficking QA: targeting, tags, VAST/trackers before launch",
        "required": True,
    },
    {
        "id": "pacing_delivery",
        "label": "Monitor pacing / under-delivery / discrepancy with tech",
        "required": False,
    },
    {
        "id": "billing_reconciliation",
        "label": "Billing reconciliation: delivered vs billed impressions",
        "required": False,
    },
    {
        "id": "viewability",
        "label": "Optional: MOAT / IAS / DV360 viewability",
        "required": False,
    },
]
