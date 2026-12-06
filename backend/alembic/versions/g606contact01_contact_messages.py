"""Persist contact messages sent by authenticated accounts."""
from alembic import op
import sqlalchemy as sa

revision = "g606contact01"
down_revision = "f605habits02"
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.create_table(
        "contact_messages",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("sender_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("sender_name", sa.String(100), nullable=False),
        sa.Column("sender_email", sa.String(254), nullable=False),
        sa.Column("subject", sa.String(120), nullable=False),
        sa.Column("message", sa.String(2000), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.CheckConstraint("subject ~ '[^[:space:]]'", name="ck_contact_subject_nonblank"),
        sa.CheckConstraint("message ~ '[^[:space:]]'", name="ck_contact_message_nonblank"),
    )
    op.create_index("ix_contact_messages_sender_id", "contact_messages", ["sender_id"])


def downgrade() -> None:
    bind = op.get_bind()
    bind.execute(sa.text("LOCK TABLE contact_messages IN ACCESS EXCLUSIVE MODE"))
    if bind.scalar(sa.text("SELECT EXISTS (SELECT 1 FROM contact_messages)")):
        raise RuntimeError("Contact downgrade refused: existing messages must be preserved")
    op.drop_table("contact_messages")
