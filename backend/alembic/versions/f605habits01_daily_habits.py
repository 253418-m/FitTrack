"""Daily personal habits; no existing tables changed."""
from alembic import op
import sqlalchemy as sa
revision = "f605habits01"
down_revision = "e604reviews01"
branch_labels = None
depends_on = None

def upgrade():
    op.create_table("daily_habits",
        sa.Column("id",sa.Uuid(),primary_key=True),
        sa.Column("athlete_id",sa.Uuid(),sa.ForeignKey("users.id",ondelete="RESTRICT"),nullable=False),
        sa.Column("habit_date",sa.Date(),nullable=False),
        sa.Column("water_completed",sa.Boolean(),nullable=False),
        sa.Column("sleep_completed",sa.Boolean(),nullable=False),
        sa.Column("stretching_completed",sa.Boolean(),nullable=False),
        sa.Column("steps",sa.Integer(),nullable=False),
        sa.Column("revision",sa.Integer(),nullable=False),
        sa.Column("created_at",sa.DateTime(timezone=True),nullable=False),
        sa.Column("updated_at",sa.DateTime(timezone=True),nullable=False),
        sa.UniqueConstraint("athlete_id","habit_date",name="uq_daily_habits_athlete_date"),
        sa.CheckConstraint("steps >= 0",name="ck_daily_habits_steps"),
        sa.CheckConstraint("revision > 0",name="ck_daily_habits_revision"))

def downgrade():
    if op.get_bind().scalar(sa.text("SELECT EXISTS(SELECT 1 FROM daily_habits)")):
        raise RuntimeError("Downgrade bloqueado: conservar historial de hábitos.")
    op.drop_table("daily_habits")
