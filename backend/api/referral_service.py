"""Referral attribution for WhatsApp share deep links (Mind Fuel for 2 badge)."""

from __future__ import annotations

import time
from typing import Any

from sqlalchemy import BigInteger, Boolean, Column, Index, String, Text, UniqueConstraint
from sqlalchemy.orm import Session

from models import Base, now_ms


class ReferralRow(Base):
    __tablename__ = "referrals"

    id = Column(String, primary_key=True)
    referred_device_id = Column(String, nullable=False)
    referrer_user_id = Column(String, nullable=False)
    article_id = Column(String, nullable=True)
    attributed_at_epoch_millis = Column(BigInteger, nullable=False)
    completed_at_epoch_millis = Column(BigInteger, nullable=True)
    reward_granted = Column(Boolean, nullable=False, default=False)
    metadata_json = Column(Text, nullable=True)

    __table_args__ = (
        UniqueConstraint("referred_device_id", name="uq_referrals_referred_device"),
        Index("ix_referrals_referrer", "referrer_user_id"),
    )


def ensure_referral_schema(engine) -> None:
    ReferralRow.__table__.create(bind=engine, checkfirst=True)


def attribute_referral(
    session: Session,
    *,
    device_id: str,
    referrer_user_id: str,
    article_id: str = "",
) -> dict[str, Any]:
    device = (device_id or "").strip()
    referrer = (referrer_user_id or "").strip()
    if not device or not referrer:
        return {"accepted": False, "reason": "missing_ids"}
    if device == referrer:
        return {"accepted": False, "reason": "self_referral"}

    existing = (
        session.query(ReferralRow)
        .filter(ReferralRow.referred_device_id == device)
        .one_or_none()
    )
    if existing is not None:
        return {
            "accepted": True,
            "alreadyAttributed": True,
            "referrerUserId": existing.referrer_user_id,
        }

    row = ReferralRow(
        id=f"ref_{device}_{int(time.time() * 1000)}",
        referred_device_id=device,
        referrer_user_id=referrer[:128],
        article_id=(article_id or "").strip()[:128] or None,
        attributed_at_epoch_millis=now_ms(),
        completed_at_epoch_millis=None,
        reward_granted=False,
    )
    session.add(row)
    session.commit()
    return {
        "accepted": True,
        "alreadyAttributed": False,
        "referrerUserId": referrer,
    }


def complete_referral(
    session: Session,
    *,
    device_id: str,
    article_id: str = "",
) -> dict[str, Any]:
    device = (device_id or "").strip()
    if not device:
        return {"accepted": False, "rewardGranted": False}

    row = (
        session.query(ReferralRow)
        .filter(ReferralRow.referred_device_id == device)
        .one_or_none()
    )
    if row is None:
        return {"accepted": False, "rewardGranted": False, "reason": "not_attributed"}

    if row.completed_at_epoch_millis is not None:
        return {
            "accepted": True,
            "rewardGranted": bool(row.reward_granted),
            "referrerUserId": row.referrer_user_id,
            "alreadyCompleted": True,
        }

    row.completed_at_epoch_millis = now_ms()
    row.reward_granted = True
    if article_id:
        row.article_id = article_id.strip()[:128] or row.article_id
    session.commit()
    return {
        "accepted": True,
        "rewardGranted": True,
        "referrerUserId": row.referrer_user_id,
        "alreadyCompleted": False,
    }


def rewards_for_referrer(session: Session, *, referrer_user_id: str) -> dict[str, Any]:
    uid = (referrer_user_id or "").strip()
    if not uid:
        return {"badgeUnlocked": False, "completedCount": 0}
    count = (
        session.query(ReferralRow)
        .filter(
            ReferralRow.referrer_user_id == uid,
            ReferralRow.reward_granted.is_(True),
        )
        .count()
    )
    return {
        "badgeUnlocked": count >= 1,
        "completedCount": int(count),
        "badgeId": "mind_fuel_for_two" if count >= 1 else None,
    }
