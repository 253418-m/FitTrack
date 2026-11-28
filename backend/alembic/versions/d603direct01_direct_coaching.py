"""Direct coaching, capacity and routine cancellation."""
from alembic import op
import sqlalchemy as sa
revision = "d603direct01"
down_revision = "c602routines01"
branch_labels = None
depends_on = None


def upgrade():
    c = op.get_bind()
    if c.scalar(sa.text("SELECT EXISTS(SELECT 1 FROM trainer_athletes WHERE ended_at IS NULL GROUP BY trainer_id HAVING count(*)>10)")):
        raise RuntimeError("Ocupación superior a 10: ajuste autorizado requerido")
    if c.scalar(sa.text("SELECT EXISTS(SELECT 1 FROM routines WHERE level NOT IN ('Principiante','Intermedio','Avanzado'))")):
        raise RuntimeError("Niveles históricos incompatibles: decisión requerida")
    op.create_table("trainer_capacities",
        sa.Column("trainer_id",sa.Uuid(),sa.ForeignKey("users.id",ondelete="CASCADE"),primary_key=True),
        sa.Column("capacity",sa.Integer(),nullable=False),
        sa.Column("updated_at",sa.DateTime(timezone=True),nullable=False),
        sa.CheckConstraint("capacity >= 0",name="ck_trainer_capacity"))
    c.execute(sa.text("INSERT INTO trainer_capacities SELECT id,10,clock_timestamp() FROM users WHERE role='TRAINER'"))
    op.create_table("coaching_audit",
        sa.Column("id",sa.Uuid(),primary_key=True),
        sa.Column("relationship_id",sa.Uuid(),sa.ForeignKey("trainer_athletes.id",ondelete="RESTRICT"),nullable=False),
        sa.Column("operator",sa.String(200),nullable=False),
        sa.Column("reason",sa.String(500),nullable=False),
        sa.Column("created_at",sa.DateTime(timezone=True),nullable=False))
    op.add_column("trainer_requests",sa.Column("retirement_reason",sa.String(40)))
    c.execute(sa.text("UPDATE trainer_requests SET status='CANCELLED',resolved_at=clock_timestamp(),retirement_reason='FEATURE_RETIRED_V61' WHERE status='PENDING'"))
    op.drop_constraint("ck_relationship_end","trainer_athletes",type_="check")
    op.create_check_constraint("ck_relationship_end","trainer_athletes","(ended_at IS NULL AND ended_by IS NULL AND end_reason IS NULL) OR (ended_at IS NOT NULL AND end_reason IS NOT NULL AND ((end_reason IN ('PARTICIPANT','TRAINER_CHANGED') AND ended_by IS NOT NULL AND ended_by IN (athlete_id, trainer_id)) OR (end_reason IN ('ACCOUNT_DEACTIVATED','ADMINISTRATIVE') AND ended_by IS NULL)))")
    op.add_column("routines",sa.Column("cancelled_at",sa.DateTime(timezone=True)))
    op.add_column("routines",sa.Column("cancellation_reason",sa.String(30)))
    op.create_check_constraint("ck_routine_level","routines","level IN ('Principiante','Intermedio','Avanzado')")
    op.create_check_constraint("ck_routine_cancellation","routines","(cancelled_at IS NULL AND cancellation_reason IS NULL) OR (cancelled_at IS NOT NULL AND cancellation_reason = 'RELATIONSHIP_ENDED')")
    op.drop_index("uq_routine_athlete_date",table_name="routines")
    op.create_index("uq_routine_athlete_date","routines",["athlete_id","scheduled_date"],unique=True,
                    postgresql_where=sa.text("deleted_at IS NULL AND cancelled_at IS NULL"))


def downgrade():
    # Dropping capacity/audit/cancellation loses v6.1 business information.
    raise RuntimeError("Downgrade bloqueado: conservar historial v6.1; restauración requiere plan explícito")
