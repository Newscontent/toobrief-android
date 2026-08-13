"""EyeNewz Tech: ModelWatch, gadget stub, iOS waitlist.

Revision ID: 002_tech_vertical
Revises: 001_newsroom_cms
Create Date: 2026-08-13
"""

from typing import Sequence, Union

from alembic import op
import sqlalchemy as sa
from sqlalchemy import inspect

revision: str = "002_tech_vertical"
down_revision: Union[str, None] = "001_newsroom_cms"
branch_labels: Union[str, Sequence[str], None] = None
depends_on: Union[str, Sequence[str], None] = None


def upgrade() -> None:
    bind = op.get_bind()
    inspector = inspect(bind)
    tables = set(inspector.get_table_names())

    if "ai_models" not in tables:
        op.create_table(
            "ai_models",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("slug", sa.String(), nullable=False),
            sa.Column("name", sa.String(), nullable=False),
            sa.Column("vendor", sa.String(), nullable=False),
            sa.Column("released_at", sa.String(), nullable=True),
            sa.Column("status", sa.String(), nullable=False, server_default="ga"),
            sa.Column("pricing", sa.String(), nullable=False, server_default="api"),
            sa.Column("context_window", sa.String(), nullable=True),
            sa.Column("modalities", sa.Text(), nullable=True),
            sa.Column("best_for", sa.Text(), nullable=True),
            sa.Column("simple_take", sa.Text(), nullable=True),
            sa.Column("pro_take", sa.Text(), nullable=True),
            sa.Column("website_url", sa.String(), nullable=True),
            sa.Column("related_categories", sa.Text(), nullable=True),
            sa.Column("published", sa.Boolean(), nullable=False, server_default=sa.true()),
            sa.Column("sort_order", sa.Integer(), nullable=False, server_default="0"),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("updated_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.UniqueConstraint("slug"),
        )
        op.create_index(
            "ix_ai_models_published_sort", "ai_models", ["published", "sort_order"]
        )
        op.create_index("ix_ai_models_vendor", "ai_models", ["vendor"])

    if "gadgets" not in tables:
        op.create_table(
            "gadgets",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("slug", sa.String(), nullable=False),
            sa.Column("brand", sa.String(), nullable=False),
            sa.Column("name", sa.String(), nullable=False),
            sa.Column("category", sa.String(), nullable=False, server_default="phone"),
            sa.Column("official_url", sa.String(), nullable=True),
            sa.Column("published", sa.Boolean(), nullable=False, server_default=sa.false()),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.Column("updated_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.UniqueConstraint("slug"),
        )
        op.create_index(
            "ix_gadgets_category_published", "gadgets", ["category", "published"]
        )

    if "gadget_specs" not in tables:
        op.create_table(
            "gadget_specs",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("gadget_id", sa.String(), nullable=False),
            sa.Column("display", sa.String(), nullable=True),
            sa.Column("chip", sa.String(), nullable=True),
            sa.Column("ram", sa.String(), nullable=True),
            sa.Column("battery", sa.String(), nullable=True),
            sa.Column("price_inr", sa.String(), nullable=True),
            sa.Column("extra_json", sa.Text(), nullable=True),
            sa.Column("updated_at_epoch_millis", sa.BigInteger(), nullable=False),
        )
        op.create_index("ix_gadget_specs_gadget_id", "gadget_specs", ["gadget_id"])

    if "tech_waitlist" not in tables:
        op.create_table(
            "tech_waitlist",
            sa.Column("id", sa.String(), primary_key=True),
            sa.Column("email", sa.String(), nullable=False),
            sa.Column("platform", sa.String(), nullable=False, server_default="ios"),
            sa.Column("user_agent", sa.String(), nullable=True),
            sa.Column("created_at_epoch_millis", sa.BigInteger(), nullable=False),
            sa.UniqueConstraint("email"),
        )
        op.create_index("ix_tech_waitlist_created", "tech_waitlist", ["created_at_epoch_millis"])


def downgrade() -> None:
    op.drop_table("tech_waitlist")
    op.drop_table("gadget_specs")
    op.drop_table("gadgets")
    op.drop_table("ai_models")
