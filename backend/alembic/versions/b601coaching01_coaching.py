"""Coaching requests and historical relationships."""
from alembic import op
import sqlalchemy as sa

revision = "b601coaching01"
down_revision = "a600invites01"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table("trainer_requests",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("athlete_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("trainer_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("status", sa.String(9), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("resolved_at", sa.DateTime(timezone=True)),
        sa.CheckConstraint("athlete_id <> trainer_id", name="ck_request_participants"),
        sa.CheckConstraint("status IN ('PENDING','ACCEPTED','REJECTED','CANCELLED')", name="ck_request_status"),
        sa.CheckConstraint("(status = 'PENDING') = (resolved_at IS NULL)", name="ck_request_resolution"),
        sa.CheckConstraint("resolved_at IS NULL OR resolved_at >= created_at", name="ck_request_dates"))
    op.create_index("uq_request_pending_athlete", "trainer_requests", ["athlete_id"], unique=True, postgresql_where=sa.text("status = 'PENDING'"))
    op.create_index("ix_request_trainer_status", "trainer_requests", ["trainer_id", "status"])
    op.create_index("ix_request_athlete_status", "trainer_requests", ["athlete_id", "status"])
    op.create_table("trainer_athletes",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("athlete_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("trainer_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("started_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("ended_at", sa.DateTime(timezone=True)),
        sa.Column("ended_by", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT")),
        sa.Column("end_reason", sa.String(19)),
        sa.CheckConstraint("athlete_id <> trainer_id", name="ck_relationship_participants"),
        sa.CheckConstraint("(ended_at IS NULL AND ended_by IS NULL AND end_reason IS NULL) OR (ended_at IS NOT NULL AND end_reason IS NOT NULL AND ((end_reason = 'PARTICIPANT' AND ended_by IS NOT NULL AND ended_by IN (athlete_id, trainer_id)) OR (end_reason = 'ACCOUNT_DEACTIVATED' AND ended_by IS NULL)))", name="ck_relationship_end"),
        sa.CheckConstraint("ended_at IS NULL OR ended_at >= started_at", name="ck_relationship_dates"))
    op.create_index("uq_relationship_active_athlete", "trainer_athletes", ["athlete_id"], unique=True, postgresql_where=sa.text("ended_at IS NULL"))
    op.create_index("ix_relationship_trainer", "trainer_athletes", ["trainer_id", "ended_at"])


def downgrade():
    op.drop_table("trainer_athletes")
    op.drop_table("trainer_requests")
