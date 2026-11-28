from uuid import UUID
from sqlalchemy import select, exists, func, or_, text
from sqlalchemy.orm import Session
from app.core.errors import ApiError
from app.users.model import User
from app.invitations.model import GymInvitation
from app.coaching.model import TrainerRequest, TrainerAthlete
from app.coaching.schemas import PublicMember, RequestResponse, RelationshipResponse


def lock_coaching(db: Session) -> None:
    # Global transaction lock for this small gym. Capacity locks (60001/60002)
    # must precede this lock; coaching never acquires capacity locks.
    db.execute(text("SELECT pg_advisory_xact_lock(61001)"))


def membership():
    return exists(select(GymInvitation.id).where(
        GymInvitation.consumed_by == User.id, GymInvitation.consumed_at.is_not(None),
        GymInvitation.revoked_at.is_(None), GymInvitation.role == User.role))


def authorized(db: Session, user_id: UUID) -> User:
    user = db.scalar(select(User).where(User.id == user_id, User.is_active.is_(True), membership())
                     .execution_options(populate_existing=True))
    if user is None:
        raise ApiError(403, "MEMBERSHIP_REQUIRED", "Membresía no autorizada.")
    return user


def trainer(db: Session, trainer_id: UUID) -> User:
    user = db.scalar(select(User).where(User.id == trainer_id, User.role == "TRAINER",
                                       User.is_active.is_(True), membership()))
    if user is None:
        raise ApiError(404, "TRAINER_NOT_FOUND", "Entrenador no disponible.")
    return user


def catalog(db: Session, query: str | None):
    stmt = select(User).where(User.role == "TRAINER", User.is_active.is_(True), membership())
    if query and (q := query.strip().removeprefix("@").strip()):
        try:
            stmt = stmt.where(User.id == UUID(q))
        except ValueError:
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


def create_request(db, user_id, trainer_id):
    lock_coaching(db)
    user = authorized(db, user_id)
    trainer(db, trainer_id)
    if user.role != "ATHLETE":
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    if active(db, user_id):
        conflict("ACTIVE_RELATIONSHIP_EXISTS")
    if db.scalar(select(TrainerRequest.id).where(TrainerRequest.athlete_id == user_id, TrainerRequest.status == "PENDING")):
        conflict("PENDING_REQUEST_EXISTS")
    item = TrainerRequest(athlete_id=user_id, trainer_id=trainer_id, created_at=db.scalar(select(func.clock_timestamp())))
    db.add(item)
    db.flush()
    return request_response(db, item)


def resolve_request(db, user_id, request_id, action):
    lock_coaching(db)
    user = authorized(db, user_id)
    item = db.get(TrainerRequest, request_id)
    owner = item.athlete_id if item and action == "CANCELLED" else item.trainer_id if item else None
    expected_role = "ATHLETE" if action == "CANCELLED" else "TRAINER"
    if item is None or owner != user_id:
        raise ApiError(404, "REQUEST_NOT_FOUND", "Solicitud no disponible.")
    if user.role != expected_role:
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    if item.status != "PENDING":
        conflict("REQUEST_NOT_PENDING")
    now = db.scalar(select(func.clock_timestamp()))
    if action == "ACCEPTED":
        authorized(db, item.athlete_id)
        trainer(db, item.trainer_id)
        if active(db, item.athlete_id):
            conflict("ACTIVE_RELATIONSHIP_EXISTS")
        db.add(TrainerAthlete(athlete_id=item.athlete_id, trainer_id=item.trainer_id, started_at=now))
    item.status, item.resolved_at = action, now
    db.flush()
    return request_response(db, item)


def end_relationship(db, user_id, relationship_id):
    lock_coaching(db)
    authorized(db, user_id)
    item = db.get(TrainerAthlete, relationship_id)
    if item is None or user_id not in (item.athlete_id, item.trainer_id):
        raise ApiError(404, "RELATIONSHIP_NOT_FOUND", "Vínculo no disponible.")
    if item.ended_at:
        conflict("RELATIONSHIP_NOT_ACTIVE")
    item.ended_at = db.scalar(select(func.clock_timestamp()))
    item.ended_by, item.end_reason = user_id, "PARTICIPANT"
    db.flush()
    return relationship_response(db, item)


def deactivate_coaching(db, user_id):
    # Caller already holds capacity -> coaching lock and user row lock.
    now = db.scalar(select(func.clock_timestamp()))
    for item in db.scalars(select(TrainerRequest).where(
            or_(TrainerRequest.athlete_id == user_id, TrainerRequest.trainer_id == user_id),
            TrainerRequest.status == "PENDING")):
        item.status, item.resolved_at = "CANCELLED", now
    for item in db.scalars(select(TrainerAthlete).where(
            or_(TrainerAthlete.athlete_id == user_id, TrainerAthlete.trainer_id == user_id),
            TrainerAthlete.ended_at.is_(None))):
        item.ended_at, item.ended_by, item.end_reason = now, None, "ACCOUNT_DEACTIVATED"
