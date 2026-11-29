"""Daily routine assignments and independent completions."""
from alembic import op
import sqlalchemy as sa
revision = "c602routines01"
down_revision = "b601coaching01"
branch_labels = None
depends_on = None

def upgrade():
    op.create_index("uq_relationship_identity", "trainer_athletes", ["id","athlete_id"], unique=True)
    op.create_table("routines",
        sa.Column("id",sa.Uuid(),primary_key=True),
        sa.Column("trainer_athlete_id",sa.Uuid(),nullable=False),
        sa.Column("athlete_id",sa.Uuid(),nullable=False),
        sa.Column("scheduled_date",sa.Date(),nullable=False),
        sa.Column("name",sa.String(100),nullable=False),
        sa.Column("muscle_group",sa.String(100),nullable=False),
        sa.Column("level",sa.String(50),nullable=False),
        sa.Column("duration_min",sa.Integer(),nullable=False),
        sa.Column("revision",sa.Integer(),nullable=False),
        sa.Column("created_at",sa.DateTime(timezone=True),nullable=False),
        sa.Column("updated_at",sa.DateTime(timezone=True),nullable=False),
        sa.Column("deleted_at",sa.DateTime(timezone=True)),
        sa.ForeignKeyConstraint(["trainer_athlete_id","athlete_id"],["trainer_athletes.id","trainer_athletes.athlete_id"],name="fk_routine_relationship_athlete",ondelete="RESTRICT"),
        sa.CheckConstraint("duration_min BETWEEN 1 AND 1440",name="ck_routine_duration"),
        sa.CheckConstraint("revision > 0",name="ck_routine_revision"),
        sa.CheckConstraint("length(trim(name)) > 0 AND length(trim(muscle_group)) > 0 AND length(trim(level)) > 0",name="ck_routine_text"))
    op.create_index("uq_routine_athlete_date","routines",["athlete_id","scheduled_date"],unique=True,postgresql_where=sa.text("deleted_at IS NULL"))
    op.create_index("ix_routine_relationship_date","routines",["trainer_athlete_id","scheduled_date"])
    op.create_table("exercises",
        sa.Column("id",sa.Uuid(),primary_key=True),
        sa.Column("routine_id",sa.Uuid(),sa.ForeignKey("routines.id",ondelete="RESTRICT"),nullable=False),
        sa.Column("name",sa.String(100),nullable=False),
        sa.Column("sets",sa.Integer(),nullable=False),
        sa.Column("repetitions",sa.Integer(),nullable=False),
        sa.Column("position",sa.Integer(),nullable=False),
        sa.CheckConstraint("sets BETWEEN 1 AND 100 AND repetitions BETWEEN 1 AND 1000",name="ck_exercise_counts"),
        sa.CheckConstraint("position >= 0",name="ck_exercise_position"),
        sa.CheckConstraint("length(trim(name)) > 0",name="ck_exercise_name"))
    op.create_index("uq_exercise_position","exercises",["routine_id","position"],unique=True)
    op.create_table("routine_completions",
        sa.Column("id",sa.Uuid(),primary_key=True),
        sa.Column("routine_id",sa.Uuid(),sa.ForeignKey("routines.id",ondelete="RESTRICT"),nullable=False,unique=True),
        sa.Column("completed_at",sa.DateTime(timezone=True),nullable=False))

def downgrade():
    op.drop_table("routine_completions")
    op.drop_table("exercises")
    op.drop_table("routines")
    op.drop_index("uq_relationship_identity",table_name="trainer_athletes")
