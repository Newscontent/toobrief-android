"""Retention analytics from user_events (D1 / D7 style)."""

from __future__ import annotations

from collections import defaultdict
from datetime import datetime, timedelta, timezone


def compute_retention(session, days: int = 14) -> dict:
    from models import UserEventRow

    now = datetime.now(timezone.utc)
    since_ms = int((now - timedelta(days=days)).timestamp() * 1000)
    rows = (
        session.query(UserEventRow.device_id, UserEventRow.recorded_at_epoch_millis)
        .filter(UserEventRow.recorded_at_epoch_millis >= since_ms)
        .all()
    )

    # device -> set of UTC calendar days with any activity
    activity: dict[str, set[str]] = defaultdict(set)
    for device_id, recorded_ms in rows:
        if not device_id:
            continue
        day = datetime.fromtimestamp(recorded_ms / 1000, tz=timezone.utc).date().isoformat()
        activity[device_id].add(day)

    # Cohort by first-seen day
    first_day: dict[str, str] = {
        device: min(days_set) for device, days_set in activity.items() if days_set
    }

    cohorts: dict[str, list[str]] = defaultdict(list)
    for device, day0 in first_day.items():
        cohorts[day0].append(device)

    report = []
    for day0 in sorted(cohorts.keys()):
        devices = cohorts[day0]
        size = len(devices)
        if size == 0:
            continue
        d0 = datetime.fromisoformat(day0).date()
        d1 = (d0 + timedelta(days=1)).isoformat()
        d7 = (d0 + timedelta(days=7)).isoformat()
        returned_d1 = sum(1 for d in devices if d1 in activity[d])
        returned_d7 = sum(1 for d in devices if d7 in activity[d])
        report.append(
            {
                "cohortDay": day0,
                "cohortSize": size,
                "d1Returned": returned_d1,
                "d1Rate": round(returned_d1 / size, 4),
                "d7Returned": returned_d7,
                "d7Rate": round(returned_d7 / size, 4),
            }
        )

    active_devices = len(activity)
    return {
        "windowDays": days,
        "activeDevices": active_devices,
        "cohorts": report,
        "summary": {
            "avgD1Rate": _avg([c["d1Rate"] for c in report if c["cohortSize"] >= 3]),
            "avgD7Rate": _avg([c["d7Rate"] for c in report if c["cohortSize"] >= 3]),
        },
    }


def _avg(values: list[float]) -> float | None:
    if not values:
        return None
    return round(sum(values) / len(values), 4)
