from datetime import datetime, timezone, timedelta
from uuid import UUID
from sqlalchemy import select, func
from sqlalchemy.orm import Session
from tests.test_habits import database, api, gym, h, save, path, body, call
from app.habits import service as s
from app.habits.model import DailyHabit
from app.habits.schemas import ManualInput
from app.routines.service import gym_today
from app.invitations.service import deactivate_user

def test_read_and_rollback(h):
    aid=UUID(h[1]["a"]["user"]["id"])
    call(h,"get",path());call(h,"get","/habits/history")
    with Session(h[2]) as db:
        assert db.scalar(select(func.count()).select_from(DailyHabit).where(DailyHabit.athlete_id==aid))==0
        s.mutate(db,aid,s.gym_today(),None,None,ManualInput(**body()))
        db.rollback()
    assert not call(h,"get",path()).json()["exists"]

def test_deactivated(h):
    with Session(h[2]) as db:
        deactivate_user(db,UUID(h[1]["a"]["user"]["id"]));db.commit()
    assert call(h,"get",path()).status_code==401

def test_merida_midnight():
    assert gym_today(datetime(2027,1,1,5,59,tzinfo=timezone.utc)).isoformat()=="2026-12-31"
    assert gym_today(datetime(2027,1,1,6,0,tzinfo=timezone.utc)).isoformat()=="2027-01-01"

def test_zero_and_unmark(h):
    row=save(h,water_completed=False,sleep_completed=False,stretching_completed=False).json()
    assert row["completed_count"]==0
    row=save(h,row).json();assert row["goal_reached"]
    row=save(h,row,stretching_completed=False).json();assert not row["goal_reached"]
    assert call(h,"get","/habits/history").json()["current_streak"]==0
    assert call(h,"get","/habits/history?from=2025-01-01&to=2027-01-01").status_code==422

def test_steps_create_and_stale(h):
    r=call(h,"put",path()+"/steps",json=dict(expected_reset_generation=0,expected_id=None,expected_revision=None,steps=8000))
    assert r.status_code==201
    row=r.json();assert row["completed_count"]==1
    new=save(h,row).json();assert new["completed_count"]==4
    assert call(h,"put",path()+"/steps",json=dict(expected_reset_generation=0,expected_id=row["id"],expected_revision=row["revision"],steps=9000)).status_code==409
