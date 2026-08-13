"""Tests for referral attribute / complete / rewards."""

from __future__ import annotations

import pytest
from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker

from models import Base, ReferralRow
from referral_service import (
    REFERRAL_BADGE_THRESHOLD,
    attribute_referral,
    complete_referral,
    referral_rewards,
)


@pytest.fixture()
def session():
    engine = create_engine("sqlite:///:memory:")
    Base.metadata.create_all(engine)
    Session = sessionmaker(bind=engine)
    with Session() as s:
        yield s


def test_attribute_and_complete_unlocks_badge(session):
    a1 = attribute_referral(
        session, ref="referrer-1", invitee_device_id="invitee-1", article_id="a1"
    )
    assert a1["accepted"] is True
    assert a1["status"] == "attributed"

    c1 = complete_referral(session, invitee_device_id="invitee-1", article_id="a1")
    assert c1["completed"] is True

    a2 = attribute_referral(
        session, ref="referrer-1", invitee_device_id="invitee-2", article_id="a2"
    )
    assert a2["accepted"] is True
    complete_referral(session, invitee_device_id="invitee-2", article_id="a2")

    rewards = referral_rewards(session, device_id="referrer-1")
    assert rewards["completedInvites"] == REFERRAL_BADGE_THRESHOLD
    assert rewards["badgeUnlocked"] is True
    assert rewards["badgeName"] == "Mind Fuel for 2"


def test_self_referral_rejected(session):
    with pytest.raises(ValueError):
        attribute_referral(
            session, ref="same", invitee_device_id="same", article_id=""
        )


def test_duplicate_pair_idempotent(session):
    attribute_referral(session, ref="r", invitee_device_id="i", article_id="x")
    again = attribute_referral(session, ref="r", invitee_device_id="i", article_id="y")
    assert again["alreadyExists"] is True
    assert session.query(ReferralRow).count() == 1
