"""Persist real trainer reviews."""
from alembic import op
import sqlalchemy as sa
revision = "e604reviews01"
down_revision = "d603direct02"
branch_labels = None
depends_on = None


def upgrade():
    op.create_table("trainer_reviews",
        sa.Column("id", sa.Uuid(), primary_key=True),
        sa.Column("athlete_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("trainer_id", sa.Uuid(), sa.ForeignKey("users.id", ondelete="RESTRICT"), nullable=False),
        sa.Column("rating", sa.Integer(), nullable=False),
        sa.Column("comment", sa.String(500)),
        sa.Column("created_at", sa.DateTime(timezone=True), nullable=False),
        sa.Column("updated_at", sa.DateTime(timezone=True), nullable=False),
        sa.CheckConstraint("rating BETWEEN 1 AND 5", name="ck_review_rating"),
        sa.CheckConstraint("athlete_id <> trainer_id", name="ck_review_participants"))
    op.create_index("uq_review_pair", "trainer_reviews", ["athlete_id", "trainer_id"], unique=True)
    op.create_index("ix_review_trainer_page", "trainer_reviews", ["trainer_id", "updated_at", "id"])


def downgrade():
    if op.get_bind().scalar(sa.text("SELECT count(*) FROM trainer_reviews")):
        raise RuntimeError("Downgrade bloqueado: existen opiniones persistidas")
    op.drop_table("trainer_reviews")
