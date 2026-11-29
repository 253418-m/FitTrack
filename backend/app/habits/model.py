from datetime import date, datetime
from uuid import UUID, uuid4
from sqlalchemy import Boolean, CheckConstraint, Date, DateTime, ForeignKey, Integer, Uuid, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column
from app.db.base import Base
from app.users.model import utc_now

class HabitResetGeneration(Base):
    __tablename__ = "habit_reset_generations"
    __table_args__ = (CheckConstraint("generation > 0", name="ck_habit_reset_generation"),)
    athlete_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"), primary_key=True)
    habit_date: Mapped[date] = mapped_column(Date, primary_key=True)
    generation: Mapped[int] = mapped_column(Integer)

class DailyHabit(Base):
    __tablename__ = "daily_habits"
    __table_args__ = (
        UniqueConstraint("athlete_id", "habit_date", name="uq_daily_habits_athlete_date"),
        CheckConstraint("revision > 0", name="ck_daily_habits_revision"),
        CheckConstraint("steps >= 0", name="ck_daily_habits_steps"),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    athlete_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    habit_date: Mapped[date] = mapped_column(Date)
    water_completed: Mapped[bool] = mapped_column(Boolean, default=False)
    sleep_completed: Mapped[bool] = mapped_column(Boolean, default=False)
    stretching_completed: Mapped[bool] = mapped_column(Boolean, default=False)
    steps: Mapped[int] = mapped_column(Integer, default=0)
    revision: Mapped[int] = mapped_column(Integer, default=1)
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
