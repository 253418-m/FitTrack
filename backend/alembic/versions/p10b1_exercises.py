"""Track confirmed exercises on the existing exercise rows."""

from alembic import op
import sqlalchemy as sa

revision = "p10b1_exercises"
down_revision = "p09b01_admin"
branch_labels = None
depends_on = None


def upgrade():
    op.add_column("exercises", sa.Column("completed_at", sa.DateTime(timezone=True), nullable=True))
    op.execute("""
        UPDATE exercises AS exercise
        SET completed_at = completion.completed_at
        FROM routine_completions AS completion
        WHERE exercise.routine_id = completion.routine_id
    """)


def downgrade():
    if op.get_bind().scalar(sa.text("""
        SELECT EXISTS (
            SELECT 1 FROM exercises AS exercise
            WHERE exercise.completed_at IS NOT NULL
              AND NOT EXISTS (
                  SELECT 1 FROM routine_completions AS completion
                  WHERE completion.routine_id = exercise.routine_id
              )
        )
    """)):
        raise RuntimeError("Downgrade would discard partial exercise progress")
    op.drop_column("exercises", "completed_at")
