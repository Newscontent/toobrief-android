"""Baseline additive: staff users, editorial drafts, article attribution.

Revision ID: 001_newsroom_cms
Revises:
Create Date: 2026-08-03
"""

from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy import inspect

revision: str = "001_newsroom_cms"
down_revision: Union[str, None] = None
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    bind = op.get_bind()
    inspector = inspect(bind)
    tables = set(inspector.get_table_names())

    # Additive columns on existing articles (safe IF NOT EXISTS).
    op.execute(
        "ALTER TABLE articles ADD COLUMN IF NOT EXISTS origin VARCHAR NOT NULL DEFAULT 'pipeline'"
    )
    op.execute("ALTER TABLE articles ADD COLUMN IF NOT EXISTS image_rights VARCHAR")
    op.execute("ALTER TABLE articles ADD COLUMN IF NOT EXISTS authored_by VARCHAR")
    op.execute(
        "ALTER TABLE articles ADD COLUMN IF NOT EXISTS editorial_draft_id VARCHAR"
    )
    op.execute("ALTER TABLE articles ADD COLUMN IF NOT EXISTS source_name VARCHAR")
    op.execute(
        "CREATE INDEX IF NOT EXISTS ix_articles_origin ON articles (origin)"
    )

    if "admin_actions" in tables:
        op.execute(
            "ALTER TABLE admin_actions ADD COLUMN IF NOT EXISTS staff_user_id VARCHAR"
        )

    if "staff_users" not in tables:
        op.create_table(
            "staff_users",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("email", sa.String(), nullable=False),
            sa.Column("username", sa.String(), nullable=False),
            sa.Column("display_name", sa.String(), nullable=False),
            sa.Column("password_hash", sa.String(), nullable=False),
            sa.Column("role", sa.String(), nullable=False, server_default="editor"),
            sa.Column("status", sa.String(), nullable=False, server_default="active"),
            sa.Column("invited_by", sa.String(), nullable=True),
            sa.Column(
                "policy_acknowledged_at_epoch_millis", sa.BigInteger(), nullable=True
            ),
            sa.Column("last_login_at_epoch_millis", sa.BigInteger(), nullable=True),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("updated_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.UniqueConstraint("email"),
            sa.UniqueConstraint("username"),
        )
        op.create_index("ix_staff_users_role", "staff_users", ["role"])
        op.create_index("ix_staff_users_status", "staff_users", ["status"])

    if "staff_invites" not in tables:
        op.create_table(
            "staff_invites",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("email", sa.String(), nullable=False),
            sa.Column("role", sa.String(), nullable=False, server_default="editor"),
            sa.Column("token_hash", sa.String(), nullable=False),
            sa.Column("invited_by", sa.String(), nullable=False),
            sa.Column("status", sa.String(), nullable=False, server_default="pending"),
            sa.Column("expires_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("accepted_at_epoch_millis", sa.BigInteger(), nullable=True),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.UniqueConstraint("token_hash"),
        )
        op.create_index("ix_staff_invites_email", "staff_invites", ["email"])

    if "editorial_drafts" not in tables:
        op.create_table(
            "editorial_drafts",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("headline", sa.String(), nullable=False, server_default=""),
            sa.Column("summary", sa.Text(), nullable=False, server_default=""),
            sa.Column(
                "category", sa.String(), nullable=False, server_default="general"
            ),
            sa.Column("tags", sa.Text(), nullable=True),
            sa.Column("source_url", sa.String(), nullable=False, server_default=""),
            sa.Column("source_name", sa.String(), nullable=False, server_default=""),
            sa.Column("image_url", sa.String(), nullable=True),
            sa.Column(
                "image_rights", sa.String(), nullable=False, server_default="uploaded"
            ),
            sa.Column("status", sa.String(), nullable=False, server_default="draft"),
            sa.Column("review_note", sa.Text(), nullable=True),
            sa.Column("scheduled_at_epoch_millis", sa.BigInteger(), nullable=True),
            sa.Column("published_article_id", sa.String(), nullable=True),
            sa.Column("authored_by", sa.String(), nullable=False),
            sa.Column("reviewed_by", sa.String(), nullable=True),
            sa.Column("language", sa.String(), nullable=False, server_default="en"),
            sa.Column("region", sa.String(), nullable=False, server_default="in"),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("updated_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("submitted_at_epoch_millis", sa.BigInteger(), nullable=True),
            sa.Column("published_at_epoch_millis", sa.BigInteger(), nullable=True),
        )
        op.create_index("ix_editorial_drafts_status", "editorial_drafts", ["status"])
        op.create_index(
            "ix_editorial_drafts_authored_by", "editorial_drafts", ["authored_by"]
        )
        op.create_index(
            "ix_editorial_drafts_scheduled",
            "editorial_drafts",
            ["scheduled_at_epoch_millis"],
        )


def downgrade() -> None:
    bind = op.get_bind()
    inspector = inspect(bind)
    tables = set(inspector.get_table_names())
    if "editorial_drafts" in tables:
        op.drop_table("editorial_drafts")
    if "staff_invites" in tables:
        op.drop_table("staff_invites")
    if "staff_users" in tables:
        op.drop_table("staff_users")
    # Do not drop article columns — safer for production datasets.
