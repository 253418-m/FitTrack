"""Preserve only reset generations to reject delayed creations."""
from alembic import op
import sqlalchemy as sa
revision = "f605habits02"
down_revision = "f605habits01"
branch_labels = None
depends_on = None

def upgrade():
    op.create_table("habit_reset_generations",
        sa.Column("athlete_id",sa.Uuid(),sa.ForeignKey("users.id",ondelete="RESTRICT"),primary_key=True),
        sa.Column("habit_date",sa.Date(),primary_key=True),
        sa.Column("generation",sa.Integer(),nullable=False),
        sa.CheckConstraint("generation > 0",name="ck_habit_reset_generation"))

def downgrade():
    if op.get_bind().scalar(sa.text("SELECT EXISTS(SELECT 1 FROM habit_reset_generations)")):
        raise RuntimeError("Downgrade bloqueado: se perdería protección de generaciones.")
    op.drop_table("habit_reset_generations")
