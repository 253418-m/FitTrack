"""Require a non-null reason for every cancellation."""
from alembic import op
import sqlalchemy as sa

revision = "d603direct02"
down_revision = "d603direct01"
branch_labels = None
depends_on = None

OLD = "(cancelled_at IS NULL AND cancellation_reason IS NULL) OR (cancelled_at IS NOT NULL AND cancellation_reason = 'RELATIONSHIP_ENDED')"
NEW = "(cancelled_at IS NULL AND cancellation_reason IS NULL) OR (cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL AND cancellation_reason = 'RELATIONSHIP_ENDED')"


def upgrade():
    if op.get_bind().scalar(sa.text("SELECT EXISTS(SELECT 1 FROM routines WHERE NOT COALESCE((" + NEW + "),false))")):
        raise RuntimeError("Cancelaciones incompatibles: decisión explícita requerida")
    op.drop_constraint("ck_routine_cancellation", "routines", type_="check")
    op.create_check_constraint("ck_routine_cancellation", "routines", NEW)


def downgrade():
    # Only relax this correction; never cross the d603direct01 boundary.
    op.drop_constraint("ck_routine_cancellation", "routines", type_="check")
    op.create_check_constraint("ck_routine_cancellation", "routines", OLD)
