from datetime import datetime, timezone
from zoneinfo import ZoneInfo
from sqlalchemy import select, func
from sqlalchemy.orm import joinedload
from sqlalchemy.exc import IntegrityError
from app.coaching.service import lock_coaching, authorized, active, conflict
from app.coaching.model import TrainerAthlete
from app.coaching.schemas import PublicMember
from app.core.errors import ApiError
from app.users.model import User
from app.routines.model import Routine, Exercise, RoutineCompletion
from app.routines.schemas import RoutineResponse, ExerciseResponse

GYM_ZONE = ZoneInfo("America/Merida")

def gym_today(now=None):
    return (now or datetime.now(timezone.utc)).astimezone(GYM_ZONE).date()

def status(item, today):
    if item.completion is not None:
        return "COMPLETED"
    if item.cancelled_at is not None:
        return "CANCELLED"
    return "SCHEDULED" if item.scheduled_date > today else "MISSED" if item.scheduled_date < today else "PENDING"

def visible(db, user):
    stmt = select(Routine, TrainerAthlete, User).join(TrainerAthlete, Routine.trainer_athlete_id == TrainerAthlete.id).join(User, User.id == TrainerAthlete.trainer_id).where(Routine.deleted_at.is_(None))
    if user.role == "TRAINER":
        return stmt.where(TrainerAthlete.trainer_id == user.id)
    return stmt.where(Routine.athlete_id == user.id, TrainerAthlete.ended_at.is_(None), User.is_active.is_(True))

def response(db, item, link, trainer, athlete=None, today=None):
    athlete = athlete or db.get(User, item.athlete_id)
    return RoutineResponse(id=item.id, relationship_id=link.id, athlete=PublicMember.model_validate(athlete),
        trainer=PublicMember.model_validate(trainer), scheduled_date=item.scheduled_date, name=item.name,
        muscle_group=item.muscle_group, level=item.level, duration_minutes=item.duration_min,
        status=status(item, today or gym_today()), completed_at=item.completion.completed_at if item.completion else None,
        cancelled_at=item.cancelled_at, cancellation_reason=item.cancellation_reason,
        created_at=item.created_at, updated_at=item.updated_at, revision=item.revision,
        exercises=[ExerciseResponse.model_validate(e) for e in item.exercises])

def listing(db, user, scheduled_date=None, athlete_id=None):
    stmt = visible(db, user)
    if athlete_id is not None:
        if user.role != "TRAINER":
            raise ApiError(403, "FORBIDDEN", "Filtro no permitido.")
        stmt = stmt.where(Routine.athlete_id == athlete_id)
    if scheduled_date is not None:
        stmt = stmt.where(Routine.scheduled_date == scheduled_date)
    rows = db.execute(stmt.order_by(Routine.scheduled_date.desc(), Routine.id)).all()
    # Batch public athlete identities; exercises/completion use selectin (no N+1).
    ids = {r.athlete_id for r, _, _ in rows}
    members = {u.id:u for u in db.scalars(select(User).where(User.id.in_(ids)))} if ids else {}
    today = gym_today()
    return [response(db, r, link, trainer, members[r.athlete_id], today) for r,link,trainer in rows]

def get(db, user, routine_id):
    row = db.execute(visible(db, user).where(Routine.id == routine_id)).first()
    if row is None:
        raise ApiError(404, "ROUTINE_NOT_FOUND", "Rutina no disponible.")
    return row

def flush(db):
    try:
        db.flush()
    except IntegrityError as exc:
        name = getattr(getattr(exc.orig, "diag", None), "constraint_name", None)
        if name == "uq_routine_athlete_date":
            raise ApiError(409, "ROUTINE_DATE_CONFLICT", "Ya existe una rutina para esa fecha.") from None
        raise

def fields(item, data):
    for key in ("scheduled_date", "name", "muscle_group", "level"):
        setattr(item, key, getattr(data,key))
    item.duration_min = data.duration_minutes

def replace_exercises(db, item, data):
    proposed = [e.model_dump() for e in sorted(data.exercises, key=lambda e: e.position)]
    confirmed = [exercise for exercise in item.exercises if exercise.completed_at is not None]
    retained = {e.position: e for e in confirmed if e.position < len(proposed)
                and all(getattr(e, key) == value for key, value in proposed[e.position].items())}
    if confirmed and (item.scheduled_date != data.scheduled_date or len(retained) != len(confirmed)):
        conflict("ROUTINE_NOT_EDITABLE")
    item.exercises = list(retained.values())
    db.flush()
    item.exercises = [retained.get(e["position"]) or Exercise(**e) for e in proposed]

def create(db, user_id, data):
    lock_coaching(db)
    user = authorized(db, user_id)
    link = active(db, data.athlete_id)
    if user.role != "TRAINER":
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    if link is None or link.trainer_id != user.id:
        conflict("RELATIONSHIP_NOT_ACTIVE")
    authorized(db, link.athlete_id)
    if data.scheduled_date < gym_today():
        conflict("ROUTINE_NOT_EDITABLE")
    item = Routine(trainer_athlete_id=link.id, athlete_id=link.athlete_id)
    fields(item, data)
    item.exercises = [Exercise(**e.model_dump()) for e in sorted(data.exercises,key=lambda e:e.position)]
    db.add(item)
    flush(db)
    result = response(db,item,link,user)
    return result

def mutate(db, user_id, routine_id, revision, data=None):
    lock_coaching(db)
    user = authorized(db, user_id)
    item, link, trainer = get(db, user, routine_id)
    if user.role != "TRAINER":
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    code = "ROUTINE_NOT_EDITABLE" if data is not None else "ROUTINE_NOT_DELETABLE"
    if item.revision != revision:
        conflict("VERSION_CONFLICT")
    if item.cancelled_at or link.ended_at or item.completion or item.scheduled_date < gym_today():
        conflict(code)
    authorized(db, link.athlete_id)
    if data is not None and data.scheduled_date < gym_today():
        conflict(code)
    now = db.scalar(select(func.clock_timestamp()))
    if data is None:
        item.deleted_at = now
    else:
        replace_exercises(db,item,data)
        fields(item,data)
    item.updated_at, item.revision = now, item.revision + 1
    flush(db)
    return response(db,item,link,trainer)

def complete(db, user_id, routine_id, *, exercise_id=None):
    lock_coaching(db)
    user = authorized(db,user_id)
    item, link, trainer = get(db,user,routine_id)
    if user.role != "ATHLETE":
        raise ApiError(403,"FORBIDDEN","Acceso no permitido.")
    authorized(db, link.trainer_id)
    if item.cancelled_at or item.scheduled_date != gym_today():
        conflict("ROUTINE_NOT_COMPLETABLE")
    exercises = item.exercises
    if exercise_id is not None:
        exercises = [exercise for exercise in exercises if exercise.id == exercise_id]
        if not exercises:
            raise ApiError(404, "EXERCISE_NOT_FOUND", "Ejercicio no disponible.")
    remaining = [exercise for exercise in exercises if exercise.completed_at is None]
    if item.completion is not None or not remaining:
        return response(db, item, link, trainer), False

    now = db.scalar(select(func.clock_timestamp()))
    for exercise in remaining:
        exercise.completed_at = now
    created = all(exercise.completed_at is not None for exercise in item.exercises)
    if created:
        item.completion = RoutineCompletion(completed_at=now)
    item.updated_at, item.revision = now, item.revision + 1
    flush(db)
    return response(db, item, link, trainer), created
