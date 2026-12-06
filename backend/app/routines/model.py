from datetime import date, datetime
from uuid import UUID, uuid4
from sqlalchemy import CheckConstraint, Date, DateTime, ForeignKey, ForeignKeyConstraint, Index, Integer, String, Uuid, text
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.db.base import Base
from app.users.model import utc_now

class Routine(Base):
    __tablename__ = "routines"
    __table_args__ = (
        ForeignKeyConstraint(["trainer_athlete_id", "athlete_id"], ["trainer_athletes.id", "trainer_athletes.athlete_id"], name="fk_routine_relationship_athlete", ondelete="RESTRICT"),
        CheckConstraint("duration_min BETWEEN 1 AND 1440", name="ck_routine_duration"),
        CheckConstraint("revision > 0", name="ck_routine_revision"),
        CheckConstraint("level IN ('Principiante','Intermedio','Avanzado')", name="ck_routine_level"),
        CheckConstraint("(cancelled_at IS NULL AND cancellation_reason IS NULL) OR (cancelled_at IS NOT NULL AND cancellation_reason IS NOT NULL AND cancellation_reason = 'RELATIONSHIP_ENDED')", name="ck_routine_cancellation"),
        CheckConstraint("length(trim(name)) > 0 AND length(trim(muscle_group)) > 0 AND length(trim(level)) > 0", name="ck_routine_text"),
        Index("uq_routine_athlete_date", "athlete_id", "scheduled_date", unique=True, postgresql_where=text("deleted_at IS NULL AND cancelled_at IS NULL")),
        Index("ix_routine_relationship_date", "trainer_athlete_id", "scheduled_date"),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    trainer_athlete_id: Mapped[UUID] = mapped_column(Uuid)
    athlete_id: Mapped[UUID] = mapped_column(Uuid)
    scheduled_date: Mapped[date] = mapped_column(Date)
    name: Mapped[str] = mapped_column(String(100))
    muscle_group: Mapped[str] = mapped_column(String(100))
    level: Mapped[str] = mapped_column(String(50))
    duration_min: Mapped[int] = mapped_column(Integer)
    revision: Mapped[int] = mapped_column(Integer, default=1)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    deleted_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    cancelled_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    cancellation_reason: Mapped[str | None] = mapped_column(String(30))
    exercises: Mapped[list["Exercise"]] = relationship(cascade="all, delete-orphan", order_by="Exercise.position", lazy="selectin")
    completion: Mapped["RoutineCompletion | None"] = relationship(uselist=False, lazy="selectin")

class Exercise(Base):
    __tablename__ = "exercises"
    __table_args__ = (
        CheckConstraint("sets BETWEEN 1 AND 100 AND repetitions BETWEEN 1 AND 1000", name="ck_exercise_counts"),
        CheckConstraint("position >= 0", name="ck_exercise_position"),
        CheckConstraint("length(trim(name)) > 0", name="ck_exercise_name"),
        Index("uq_exercise_position", "routine_id", "position", unique=True),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    routine_id: Mapped[UUID] = mapped_column(ForeignKey("routines.id", ondelete="RESTRICT"))
    name: Mapped[str] = mapped_column(String(100))
    sets: Mapped[int] = mapped_column(Integer)
    repetitions: Mapped[int] = mapped_column(Integer)
    position: Mapped[int] = mapped_column(Integer)
    completed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))

class RoutineCompletion(Base):
    __tablename__ = "routine_completions"
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    routine_id: Mapped[UUID] = mapped_column(ForeignKey("routines.id", ondelete="RESTRICT"), unique=True)
    completed_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
