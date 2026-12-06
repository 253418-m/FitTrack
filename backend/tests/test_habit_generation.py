from concurrent.futures import ThreadPoolExecutor
from uuid import UUID
import pytest
from sqlalchemy import select, func, text
from sqlalchemy.orm import Session
from tests.test_habits import database, api, gym, h, save, call, path, body
from app.habits import service as s
from app.habits.model import DailyHabit,HabitResetGeneration
from alembic import command
from alembic.config import Config

def reset(h,row):
    return call(h,"delete",path(),params=dict(expected_id=row["id"],expected_revision=row["revision"]))

@pytest.mark.parametrize("steps",[False,True])
def test_old_creation_after_reset(h,steps):
    old=dict(expected_id=None,expected_revision=None,expected_reset_generation=0,steps=8000) if steps else body()
    row=save(h).json()
    assert reset(h,row).status_code==204
    assert call(h,"put",path()+("/steps" if steps else ""),json=old).status_code==409
    absent=call(h,"get",path()).json()
    assert not absent["exists"] and absent["reset_generation"]==1
    assert call(h,"get","/habits/history").json()["today"]==absent
    fresh=call(h,"put",path()+("/steps" if steps else ""),json=dict(old,expected_reset_generation=1))
    assert fresh.status_code==201 and fresh.json()["reset_generation"]==1
    assert fresh.json()["id"]!=row["id"]
    assert save(h,row).status_code==409

def test_no_side_effect_and_isolation(h):
    call(h,"get",path());call(h,"get","/habits/history")
    aid=UUID(h[1]["a"]["user"]["id"])
    with Session(h[2]) as db:
        assert db.scalar(select(func.count()).select_from(HabitResetGeneration).where(HabitResetGeneration.athlete_id==aid))==0
    row=save(h).json();assert reset(h,row).status_code==204
    assert call(h,"get",path(),"b").json()["reset_generation"]==0
    assert save(h,expected_reset_generation=0).status_code==409
    assert call(h,"get","/habits/history").json()["current_streak"]==0

def test_reset_rollback(h):
    row=save(h).json();aid=UUID(h[1]["a"]["user"]["id"])
    with Session(h[2]) as db:
        s.mutate(db,aid,s.gym_today(),UUID(row["id"]),row["revision"],remove=True)
        db.rollback()
    assert call(h,"get",path()).json()==row

def test_concurrent_resets_increment_once(h):
    row=save(h).json()
    with ThreadPoolExecutor(2) as p:codes=list(p.map(lambda _:reset(h,row).status_code,[0,1]))
    assert sorted(codes)==[204,409]
    assert call(h,"get",path()).json()["reset_generation"]==1
    new=save(h,expected_reset_generation=1).json()
    assert reset(h,new).status_code==204
    assert call(h,"get",path()).json()["reset_generation"]==2

@pytest.mark.parametrize("value",[None,-1,True,1.5,"0"])
def test_generation_strict(h,value):
    assert save(h,expected_reset_generation=value).status_code==422

def test_downgrade_generation_protection(h):
    row=save(h).json();assert reset(h,row).status_code==204
    with h[2].connect() as c:
        tx=c.begin();cfg=Config("alembic.ini");cfg.attributes["connection"]=c
        with pytest.raises(RuntimeError, match="would lose administrative data or assigned folios"):
            command.downgrade(cfg, "f605habits01")
        assert c.scalar(text("SELECT max(generation) FROM habit_reset_generations")) >= 1
        tx.rollback()
