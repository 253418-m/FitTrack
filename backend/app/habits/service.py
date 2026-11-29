from datetime import timedelta, timezone
from sqlalchemy import select
from app.coaching.service import authorized, lock_coaching
from app.core.errors import ApiError
from app.users.model import UserRole, utc_now
from app.routines.service import gym_today
from app.habits.model import DailyHabit
from app.habits.schemas import DailyResponse, Summary, WeekDay

MANUAL = ("water_completed", "sleep_completed", "stretching_completed")

def response(day, row=None):
    values = {key: bool(getattr(row, key, False)) for key in MANUAL}
    steps = row.steps if row else 0
    count = sum(values.values()) + int(steps >= 8000)
    return DailyResponse(exists=row is not None, id=row.id if row else None, habit_date=day,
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

def read(db, athlete_id, day):
    row = db.scalar(select(DailyHabit).where(DailyHabit.athlete_id == athlete_id, DailyHabit.habit_date == day))
    return response(day, row)

def summary(db, athlete_id, start=None, end=None):
    today = gym_today()
    monday = today - timedelta(days=today.weekday())
    start, end = start or monday, end or monday + timedelta(days=6)
    if end < start or (end-start).days > 365:
        raise ApiError(422, "VALIDATION_ERROR", "Rango máximo de 366 fechas.")
    # One statement gives history, today, week and streak inputs a common PostgreSQL snapshot.
    rows = list(db.scalars(select(DailyHabit).where(DailyHabit.athlete_id == athlete_id,
        DailyHabit.habit_date <= today).order_by(DailyHabit.habit_date)))
    records = {r.habit_date: response(r.habit_date, r) for r in rows}
    reached = {day for day, r in records.items() if r.goal_reached}
    current, best = streaks(reached, today)
    week = []
    for i in range(7):
        day = monday + timedelta(days=i)
        r = records.get(day) or response(day)
        state = "FUTURE" if day > today else ("TODAY_REACHED" if r.goal_reached else "TODAY_PENDING") if day == today else ("PAST_REACHED" if r.goal_reached else "PAST_NOT_REACHED")
        week.append(WeekDay(date=day, state=state, record=r))
    daily = records.get(today) or response(today)
    return Summary(business_date=today, today=daily, completed_count=daily.completed_count,
        goal_reached=daily.goal_reached, progress_percent=daily.progress_percent,
        current_streak=current, best_streak=best, week=week,
        history=[r for d,r in records.items() if start <= d <= end])

def mutate(db, athlete_id, day, expected_id, expected_revision, data=None, steps=False, remove=False):
    # Reuse the existing lock ordering to serialize membership deactivation too.
    lock_coaching(db)
    user = authorized(db, athlete_id)
    if user.role != UserRole.ATHLETE:
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    if day != gym_today():
        raise ApiError(422, "VALIDATION_ERROR", "Solo puede modificarse el día actual.")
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
    return response(day,row)
