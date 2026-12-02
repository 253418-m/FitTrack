"""Associate Android push registrations with authenticated users."""

from alembic import op
import sqlalchemy as sa

revision = "h608push01"
down_revision = "g606contact01"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table(
        "push_devices",
        sa.Column("installation_id", sa.Uuid(), primary_key=True),
        sa.Column("user_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="CASCADE"), nullable=False),
        sa.Column("token", sa.String(1024), nullable=False, unique=True),
        sa.Column("platform", sa.String(16), nullable=False),
        sa.Column("generation", sa.Uuid(), nullable=False),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.CheckConstraint("platform = 'ANDROID'", name="ck_push_devices_platform"),
    )
    op.create_index("ix_push_devices_user_id", "push_devices", ["user_id"])


def downgrade():
    op.drop_table("push_devices")
