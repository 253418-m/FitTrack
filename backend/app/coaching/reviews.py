"""Public reviews; writes share the coaching transaction lock."""
from datetime import datetime, timezone
from uuid import UUID, uuid4
from pydantic import BaseModel, ConfigDict, Field, StrictInt, field_validator
from sqlalchemy import CheckConstraint, DateTime, ForeignKey, Index, Integer, String, Uuid, select, func, exists, true
from sqlalchemy.orm import Mapped, mapped_column
from app.db.base import Base
from app.users.model import User, utc_now
from app.coaching.model import TrainerAthlete
from app.coaching.schemas import PublicMember
from app.coaching import service as coaching
from app.routines.model import Routine, RoutineCompletion
from app.core.errors import ApiError


class TrainerReview(Base):
    __tablename__ = "trainer_reviews"
    __table_args__ = (
        CheckConstraint("rating BETWEEN 1 AND 5", name="ck_review_rating"),
        CheckConstraint("athlete_id <> trainer_id", name="ck_review_participants"),
        Index("uq_review_pair", "athlete_id", "trainer_id", unique=True),
        Index("ix_review_trainer_page", "trainer_id", "updated_at", "id"),
    )
    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    athlete_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    trainer_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    rating: Mapped[int] = mapped_column(Integer)
    comment: Mapped[str | None] = mapped_column(String(500))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)


class ReviewInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    rating: StrictInt = Field(ge=1, le=5)
    comment: str | None = Field(default=None, max_length=500)

    @field_validator("comment", mode="before")
    @classmethod
    def normalize(cls, value):
        return (value.strip() or None) if isinstance(value, str) else value


class ReviewResponse(BaseModel):
    id: UUID
    author: PublicMember
    trainer_id: UUID
    rating: int
    comment: str | None
    created_at: datetime
    updated_at: datetime

    @field_validator("created_at", "updated_at")
    @classmethod
    def utc(cls, value):
        return value.astimezone(timezone.utc)


class ReviewPage(BaseModel):
    items: list[ReviewResponse]
    total: int
    limit: int
    offset: int


class MyReviewResponse(BaseModel):
    review: ReviewResponse | None
    eligible: bool


def eligible(db, athlete_id, trainer_id):
    return bool(db.scalar(select(exists(select(TrainerAthlete.id).where(
        TrainerAthlete.athlete_id == athlete_id, TrainerAthlete.trainer_id == trainer_id,
        TrainerAthlete.ended_at.is_(None)))))) and bool(db.scalar(select(exists(
        select(RoutineCompletion.id).join(Routine, Routine.id == RoutineCompletion.routine_id)
        .join(TrainerAthlete, TrainerAthlete.id == Routine.trainer_athlete_id).where(
            Routine.athlete_id == athlete_id, TrainerAthlete.athlete_id == athlete_id,
            TrainerAthlete.trainer_id == trainer_id, Routine.cancelled_at.is_(None))))))


def response(item, author):
    return ReviewResponse(id=item.id, author=PublicMember.model_validate(author),
        trainer_id=item.trainer_id, rating=item.rating, comment=item.comment,
        created_at=item.created_at, updated_at=item.updated_at)


def own(db, athlete_id, trainer_id):
    coaching.trainer(db, trainer_id)
    item = db.scalar(select(TrainerReview).where(
        TrainerReview.athlete_id == athlete_id, TrainerReview.trainer_id == trainer_id))
    return MyReviewResponse(review=response(item, db.get(User, athlete_id)) if item else None,
        eligible=eligible(db, athlete_id, trainer_id))


def put(db, athlete_id, trainer_id, data):
    coaching.lock_coaching(db)
    user = coaching.authorized(db, athlete_id)
    if user.role != "ATHLETE":
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    coaching.trainer(db, trainer_id)
    if not eligible(db, athlete_id, trainer_id):
        raise ApiError(403, "REVIEW_NOT_ELIGIBLE", "Necesitas un vínculo activo y una rutina completada de este entrenador.")
    item = db.scalar(select(TrainerReview).where(
        TrainerReview.athlete_id == athlete_id, TrainerReview.trainer_id == trainer_id))
    if item is None:
        now = db.scalar(select(func.clock_timestamp()))
        item = TrainerReview(athlete_id=athlete_id, trainer_id=trainer_id,
            rating=data.rating, comment=data.comment, created_at=now, updated_at=now)
        db.add(item)
    elif (item.rating, item.comment) != (data.rating, data.comment):
        item.rating, item.comment = data.rating, data.comment
        item.updated_at = db.scalar(select(func.clock_timestamp()))
    db.flush()
    return response(item, user)


def page(db, trainer_id, limit, offset):
    # Count is the driving row, so out-of-range pages retain a real total.
    total = select(func.count(TrainerReview.id).label("total")).where(
        TrainerReview.trainer_id == trainer_id).subquery()
    items = select(TrainerReview).where(TrainerReview.trainer_id == trainer_id).order_by(
        TrainerReview.updated_at.desc(), TrainerReview.id).limit(limit).offset(offset).subquery()
    from sqlalchemy.orm import aliased
    review = aliased(TrainerReview, items)
    rows = db.execute(select(total.c.total, review, User).select_from(total)
        .outerjoin(review, true()).outerjoin(User, User.id == review.athlete_id)
        .order_by(review.updated_at.desc(), review.id)).all()
    return ReviewPage(items=[response(r, u) for _, r, u in rows if r is not None],
        total=rows[0][0], limit=limit, offset=offset)
