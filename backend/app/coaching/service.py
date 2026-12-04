from uuid import UUID
from sqlalchemy import select, exists, func, or_, text
from sqlalchemy.orm import Session
from app.core.errors import ApiError
from app.admin.repository import authorized_sport_member
from app.auth.dependencies import revalidate_session
from app.users.model import User
from app.invitations.model import GymInvitation
from app.coaching.model import TrainerRequest, TrainerAthlete
from app.coaching.schemas import PublicMember, RequestResponse, RelationshipResponse


def lock_coaching(db: Session) -> None:
    # Global transaction lock for this small gym. Capacity locks (60001/60002)
    # must precede this lock; coaching never acquires capacity locks.
    db.execute(text("SELECT pg_advisory_xact_lock(61001)"))
    revalidate_session(db)


def membership(db=None):
    if db is not None and db.info.get('p09_membership'):
        return authorized_sport_member()
    return exists(select(GymInvitation.id).where(
        GymInvitation.consumed_by == User.id, GymInvitation.consumed_at.is_not(None),
        GymInvitation.revoked_at.is_(None), GymInvitation.role == User.role))


def authorized(db: Session, user_id: UUID) -> User:
    user = db.scalar(select(User).where(User.id == user_id, User.is_active.is_(True), membership(db))
                     .execution_options(populate_existing=True))
    if user is None:
        raise ApiError(403, "MEMBERSHIP_REQUIRED", "Membresía no autorizada.")
    return user


def trainer(db: Session, trainer_id: UUID) -> User:
    user = db.scalar(select(User).where(User.id == trainer_id, User.role == "TRAINER",
                                       User.is_active.is_(True), membership(db)))
    if user is None:
        raise ApiError(404, "TRAINER_NOT_FOUND", "Entrenador no disponible.")
    return user


def catalog(db: Session, query: str | None):
    stmt = select(User).where(User.role == "TRAINER", User.is_active.is_(True), membership(db))
    if query and (q := query.strip().removeprefix("@").strip()):
        escaped = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        stmt = stmt.where(or_(User.name.ilike("%"+escaped+"%", escape="\\"),
                              User.username.ilike("%"+escaped+"%", escape="\\")))
    return list(db.scalars(stmt.order_by(User.username, User.id)))


def active(db, athlete_id):
    return db.scalar(select(TrainerAthlete).where(TrainerAthlete.athlete_id == athlete_id,
                                                TrainerAthlete.ended_at.is_(None)))


def request_response(db, item):
    return RequestResponse(id=item.id, athlete=PublicMember.model_validate(db.get(User, item.athlete_id)),
        trainer=PublicMember.model_validate(db.get(User, item.trainer_id)), status=item.status,
        created_at=item.created_at, resolved_at=item.resolved_at)


def relationship_response(db, item):
    return RelationshipResponse(id=item.id, athlete=PublicMember.model_validate(db.get(User, item.athlete_id)),
        trainer=PublicMember.model_validate(db.get(User, item.trainer_id)), started_at=item.started_at,
        ended_at=item.ended_at, ended_by=item.ended_by, end_reason=item.end_reason)


def conflict(code):
    raise ApiError(409, code, "La operación entra en conflicto con el estado actual.")


def capacity_statement():
    from app.coaching.model import TrainerCapacity
    occupied = select(TrainerAthlete.trainer_id,
        func.count().label("occupied")).where(TrainerAthlete.ended_at.is_(None)).group_by(
        TrainerAthlete.trainer_id).subquery()
    count = func.coalesce(occupied.c.occupied, 0)
    return select(TrainerCapacity.trainer_id, TrainerCapacity.capacity.label("capacity_total"),
        count.label("capacity_occupied"), (TrainerCapacity.capacity-count).label("capacity_available")
    ).outerjoin(occupied, occupied.c.trainer_id == TrainerCapacity.trainer_id)


def capacity(db, trainer_id):
    from app.coaching.model import TrainerCapacity
    row = db.execute(capacity_statement().where(TrainerCapacity.trainer_id == trainer_id)).mappings().first()
    if row is None:
        raise ApiError(503, "SERVICE_UNAVAILABLE", "Capacidad no disponible.")
    return {key: row[key] for key in ("capacity_total", "capacity_occupied", "capacity_available")}


def profiles(db, query=None, available_only=False, sort="name", trainer_id=None):
    from app.coaching.schemas import TrainerProfile
    from app.coaching.reviews import TrainerReview
    ratings = select(TrainerReview.trainer_id,
        func.avg(TrainerReview.rating).label("rating_average"),
        func.count(TrainerReview.id).label("review_count")).group_by(TrainerReview.trainer_id).subquery()
    values = capacity_statement().subquery()
    stmt = select(User.id, User.name, User.username, values.c.capacity_total,
        values.c.capacity_occupied, values.c.capacity_available, ratings.c.rating_average,
        func.coalesce(ratings.c.review_count, 0).label("review_count")).join(
        values, values.c.trainer_id == User.id).outerjoin(ratings, ratings.c.trainer_id == User.id).where(
        User.role == "TRAINER", User.is_active.is_(True), membership(db))
    if trainer_id is not None:
        stmt = stmt.where(User.id == trainer_id)
    if query and (q := query.strip().removeprefix("@").strip()):
        escaped = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        stmt = stmt.where(or_(User.name.ilike("%"+escaped+"%", escape="\\"),
                              User.username.ilike("%"+escaped+"%", escape="\\")))
    if available_only:
        stmt = stmt.where(values.c.capacity_available > 0)
    ordering = [func.lower(User.name), User.id]
    if sort == "rating":
        ordering.insert(0, ratings.c.rating_average.desc().nulls_last())
    return [TrainerProfile(**row) for row in db.execute(stmt.order_by(*ordering)).mappings()]


def profile(db, trainer_id):
    result = profiles(db, trainer_id=trainer_id)
    if not result:
        raise ApiError(404, "TRAINER_NOT_FOUND", "Entrenador no disponible.")
    return result[0]


def set_capacity(db, trainer_id, value):
    from app.coaching.model import TrainerCapacity
    lock_coaching(db)
    trainer(db, trainer_id)
    if type(value) is not int or value < 0:
        raise ValueError("Capacidad inválida")
    if value < capacity(db, trainer_id)["capacity_occupied"]:
        conflict("TRAINER_CAPACITY_FULL")
    item = db.get(TrainerCapacity, trainer_id)
    item.capacity, item.updated_at = value, db.scalar(select(func.clock_timestamp()))
    db.flush()
    return capacity(db, trainer_id)


def finish(db, item, actor, reason):
    from app.routines.model import Routine
    from app.routines.service import gym_today
    now = db.scalar(select(func.clock_timestamp()))
    item.ended_at, item.ended_by, item.end_reason = now, actor, reason
    for r in db.scalars(select(Routine).where(Routine.trainer_athlete_id == item.id,
            Routine.deleted_at.is_(None), Routine.cancelled_at.is_(None),
            Routine.scheduled_date >= gym_today(), ~Routine.completion.has())):
        r.cancelled_at, r.cancellation_reason = now, "RELATIONSHIP_ENDED"
        r.updated_at, r.revision = now, r.revision+1
    db.flush()


def assign(db, athlete_id, trainer_id, expected=None):
    lock_coaching(db)
    user = authorized(db, athlete_id)
    if user.role != "ATHLETE":
        raise ApiError(403,"FORBIDDEN","Acceso no permitido.")
    current = active(db, athlete_id)
    if expected is not None and (current is None or current.id != expected):
        conflict("VERSION_CONFLICT")
    if current is not None and (expected is None or current.trainer_id == trainer_id):
        conflict("ACTIVE_RELATIONSHIP_EXISTS")
    trainer(db, trainer_id)
    if capacity(db, trainer_id)["capacity_available"] <= 0:
        conflict("TRAINER_CAPACITY_FULL")
    if current is not None:
        finish(db,current,athlete_id,"TRAINER_CHANGED")
    item = TrainerAthlete(athlete_id=athlete_id,trainer_id=trainer_id,
                          started_at=db.scalar(select(func.clock_timestamp())))
    db.add(item)
    db.flush()
    return relationship_response(db,item)


def end_relationship(db,user_id,relationship_id):
    lock_coaching(db)
    user=authorized(db,user_id)
    if user.role!="ATHLETE":
        raise ApiError(403,"FORBIDDEN","Acceso no permitido.")
    item=db.get(TrainerAthlete,relationship_id)
    if item is None or item.athlete_id!=user_id:
        raise ApiError(404,"RELATIONSHIP_NOT_FOUND","Vínculo no disponible.")
    if item.ended_at:
        conflict("RELATIONSHIP_NOT_ACTIVE")
    finish(db,item,user_id,"PARTICIPANT")
    return relationship_response(db,item)


def admin_end(db,relationship_id,operator,reason):
    from app.coaching.model import CoachingAudit
    if not operator.strip() or not reason.strip() or len(operator)>200 or len(reason)>500:
        raise ValueError("Operador y motivo requeridos")
    lock_coaching(db)
    item=db.get(TrainerAthlete,relationship_id)
    if item is None or item.ended_at:
        conflict("RELATIONSHIP_NOT_ACTIVE")
    finish(db,item,None,"ADMINISTRATIVE")
    db.add(CoachingAudit(relationship_id=item.id,operator=operator,reason=reason))
    db.flush()


def deactivate_coaching(db,user_id):
    for item in db.scalars(select(TrainerAthlete).where(
            or_(TrainerAthlete.athlete_id==user_id,TrainerAthlete.trainer_id==user_id),
            TrainerAthlete.ended_at.is_(None))):
        finish(db,item,None,"ACCOUNT_DEACTIVATED")
