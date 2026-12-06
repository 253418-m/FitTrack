from datetime import datetime
from uuid import UUID, uuid4
from sqlalchemy import CheckConstraint, DateTime, ForeignKey, Index, Integer, String, Uuid, text
from sqlalchemy.orm import Mapped, mapped_column
from app.db.base import Base
from app.users.model import utc_now


class TrainerRequest(Base):
    __tablename__ = "trainer_requests"
    __table_args__ = (
        CheckConstraint("athlete_id <> trainer_id", name="ck_request_participants"),
        CheckConstraint("status IN ('PENDING','ACCEPTED','REJECTED','CANCELLED')", name="ck_request_status"),
        CheckConstraint("(status = 'PENDING') = (resolved_at IS NULL)", name="ck_request_resolution"),
        CheckConstraint("resolved_at IS NULL OR resolved_at >= created_at", name="ck_request_dates"),
        Index("uq_request_pending_athlete", "athlete_id", unique=True, postgresql_where=text("status = 'PENDING'")),
        Index("ix_request_trainer_status", "trainer_id", "status"),
        Index("ix_request_athlete_status", "athlete_id", "status"),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    athlete_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    trainer_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    status: Mapped[str] = mapped_column(String(9), default="PENDING")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    resolved_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    retirement_reason: Mapped[str | None] = mapped_column(String(40))


class TrainerAthlete(Base):
    __tablename__ = "trainer_athletes"
    __table_args__ = (
        CheckConstraint("athlete_id <> trainer_id", name="ck_relationship_participants"),
        CheckConstraint("(ended_at IS NULL AND ended_by IS NULL AND end_reason IS NULL) OR (ended_at IS NOT NULL AND end_reason IS NOT NULL AND ((end_reason IN ('PARTICIPANT','TRAINER_CHANGED') AND ended_by IS NOT NULL AND ended_by IN (athlete_id, trainer_id)) OR (end_reason IN ('ACCOUNT_DEACTIVATED','ADMINISTRATIVE') AND ended_by IS NULL)))", name="ck_relationship_end"),
        CheckConstraint("ended_at IS NULL OR ended_at >= started_at", name="ck_relationship_dates"),
        Index("uq_relationship_identity", "id", "athlete_id", unique=True),
        Index("uq_relationship_active_athlete", "athlete_id", unique=True, postgresql_where=text("ended_at IS NULL")),
        Index("ix_relationship_trainer", "trainer_id", "ended_at"),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    athlete_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    trainer_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    started_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    ended_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    ended_by: Mapped[UUID | None] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    end_reason: Mapped[str | None] = mapped_column(String(19))


class TrainerCapacity(Base):
    __tablename__ = "trainer_capacities"
    __table_args__ = (CheckConstraint("capacity >= 0", name="ck_trainer_capacity"),)
    trainer_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="CASCADE"), primary_key=True)
    capacity: Mapped[int] = mapped_column(Integer, default=10)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)


class CoachingAudit(Base):
    __tablename__ = "coaching_audit"
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    relationship_id: Mapped[UUID] = mapped_column(ForeignKey("trainer_athletes.id", ondelete="RESTRICT"))
    operator: Mapped[str] = mapped_column(String(200))
    reason: Mapped[str] = mapped_column(String(500))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
