from datetime import timedelta, timezone
from sqlalchemy import select, literal, Date, func, and_
from app.coaching.service import authorized, lock_coaching
from app.core.errors import ApiError
from app.users.model import UserRole, utc_now
from app.routines.service import gym_today
from app.habits.model import DailyHabit, HabitResetGeneration
from app.habits.schemas import DailyResponse, Summary, WeekDay

MANUAL = ("water_completed", "sleep_completed", "stretching_completed")

def response(day, row=None, generation=0):
    values = {key: bool(getattr(row, key, False)) for key in MANUAL}
    steps = row.steps if row else 0
    count = sum(values.values()) + int(steps >= 8000)
    return DailyResponse(reset_generation=generation, exists=row is not None, id=row.id if row else None, habit_date=day,
        **values, steps=steps, steps_completed=steps >= 8000, revision=row.revision if row else None,
        created_at=row.created_at.astimezone(timezone.utc) if row else None,
        updated_at=row.updated_at.astimezone(timezone.utc) if row else None,
        completed_count=count, goal_reached=count >= 3, progress_percent=count * 25)

def streaks(reached, today):
    days = sorted(d for d in set(reached) if d <= today)
    best = run = 0
    previous = None
    for day in days:
        run = run + 1 if previous == day - timedelta(days=1) else 1
        best = max(best, run)
        previous = day
    anchor = today if today in reached else today - timedelta(days=1)
    current = 0
    while anchor in reached:
        current += 1
        anchor -= timedelta(days=1)
    return current, best

def records(db, athlete_id, days):
    # Anchor dates preserve absence; both values come from the same SQL snapshot.
    stmt = select(days.c.day, DailyHabit, func.coalesce(HabitResetGeneration.generation, 0)).select_from(days).outerjoin(
        DailyHabit, and_(DailyHabit.athlete_id == athlete_id, DailyHabit.habit_date == days.c.day)).outerjoin(
        HabitResetGeneration, and_(HabitResetGeneration.athlete_id == athlete_id, HabitResetGeneration.habit_date == days.c.day))
    return {day: response(day, row, generation) for day, row, generation in db.execute(stmt)}

def read(db, athlete_id, day):
    days = select(literal(day, type_=Date).label("day")).subquery()
    return records(db, athlete_id, days)[day]

def summary(db, athlete_id, start=None, end=None):
    today = gym_today()
    monday = today - timedelta(days=today.weekday())
    start, end = start or monday, end or monday + timedelta(days=6)
    if end < start or (end-start).days > 365:
        raise ApiError(422, "VALIDATION_ERROR", "Rango máximo de 366 fechas.")
    # One statement gives history, today, week and streak inputs a common PostgreSQL snapshot.
    days = select(DailyHabit.habit_date.label("day")).where(DailyHabit.athlete_id == athlete_id, DailyHabit.habit_date <= today).union(
        select(HabitResetGeneration.habit_date).where(HabitResetGeneration.athlete_id == athlete_id, HabitResetGeneration.habit_date <= today),
        *[select(literal(monday + timedelta(days=i), type_=Date)) for i in range(7)]).subquery()
    confirmed = records(db, athlete_id, days)
    reached = {day for day, r in confirmed.items() if r.goal_reached}
    current, best = streaks(reached, today)
    week = []
    for i in range(7):
        day = monday + timedelta(days=i)
        r = confirmed[day]
        state = "FUTURE" if day > today else ("TODAY_REACHED" if r.goal_reached else "TODAY_PENDING") if day == today else ("PAST_REACHED" if r.goal_reached else "PAST_NOT_REACHED")
        week.append(WeekDay(date=day, state=state, record=r))
    daily = confirmed[today]
    return Summary(business_date=today, today=daily, completed_count=daily.completed_count,
        goal_reached=daily.goal_reached, progress_percent=daily.progress_percent,
        current_streak=current, best_streak=best, week=week,
        history=[r for d,r in sorted(confirmed.items()) if start <= d <= end and r.exists])

def mutate(db, athlete_id, day, expected_id, expected_revision, data=None, steps=False, remove=False):
    # Reuse the existing lock ordering to serialize membership deactivation too.
    lock_coaching(db)
    user = authorized(db, athlete_id)
    if user.role != UserRole.ATHLETE:
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    if day != gym_today():
        raise ApiError(422, "VALIDATION_ERROR", "Solo puede modificarse el día actual.")
    reset = db.get(HabitResetGeneration, (athlete_id, day))
    generation = reset.generation if reset else 0
    if not remove and data.expected_reset_generation != generation:
        raise ApiError(409, "VERSION_CONFLICT", "El día fue restablecido; consulta su generación actual.")
    row = db.scalar(select(DailyHabit).where(DailyHabit.athlete_id == athlete_id,
        DailyHabit.habit_date == day).with_for_update())
    if row is None:
        if remove or expected_id is not None:
            raise ApiError(409, "VERSION_CONFLICT", "Registro ausente; consulta el estado actual.")
        row = DailyHabit(athlete_id=athlete_id, habit_date=day, steps=0,
            water_completed=False, sleep_completed=False, stretching_completed=False)
        db.add(row)
        db.flush()
    elif row.id != expected_id or row.revision != expected_revision:
        raise ApiError(409, "VERSION_CONFLICT", "Registro actualizado o reemplazado; consulta el estado actual.")
    elif remove:
        if reset is None:
            db.add(HabitResetGeneration(athlete_id=athlete_id, habit_date=day, generation=1))
        else:
            reset.generation += 1
        db.delete(row)
        db.flush()
        return None
    values = {"steps": max(row.steps, data.steps)} if steps else {key: getattr(data,key) for key in MANUAL}
    changed = any(getattr(row,k) != v for k,v in values.items())
    # Creation keeps revision 1; subsequent effective updates advance it.
    is_new = expected_id is None
    if changed:
        for key,value in values.items():
            setattr(row,key,value)
        if not is_new:
            row.revision += 1
        row.updated_at = utc_now()
    db.flush()
    return response(day,row,generation)
