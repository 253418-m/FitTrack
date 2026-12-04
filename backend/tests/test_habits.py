from datetime import date, timedelta, datetime, timezone
from concurrent.futures import ThreadPoolExecutor
from uuid import UUID, uuid4
import pytest
from sqlalchemy import select, delete, text
from sqlalchemy.orm import Session
from sqlalchemy.exc import IntegrityError
from alembic import command
from alembic.config import Config
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym, call
from app.habits import service as s
from app.habits.model import DailyHabit, HabitResetGeneration
from app.habits.schemas import StepsInput
from app.invitations.service import deactivate_user

@pytest.fixture
def h(gym):
    try:
        yield gym
    finally:
        with Session(gym[2]) as db:
            ids=[UUID(m["user"]["id"]) for m in gym[1].values()]
            db.execute(delete(DailyHabit).where(DailyHabit.athlete_id.in_(ids)))
            db.execute(delete(HabitResetGeneration).where(HabitResetGeneration.athlete_id.in_(ids)))
            db.commit()

def path(day=None):
    return "/habits/daily/"+str(day or s.gym_today())

def body(row=None, **changes):
    result=dict(expected_reset_generation=row["reset_generation"] if row else 0, expected_id=row["id"] if row else None, expected_revision=row["revision"] if row else None,
        water_completed=True, sleep_completed=True, stretching_completed=True)
    result.update(changes)
    return result

def save(h,row=None,**changes):
    return call(h,"put",path(),json=body(row,**changes))

def test_flow(h):
    first=call(h,"get",path()).json()
    assert not first["exists"] and first["revision"] is None and first["completed_count"]==0
    assert call(h,"get",path(),"b").json()==first
    made=save(h);assert made.status_code==201
    row=made.json();assert row["completed_count"]==3 and row["goal_reached"] and row["progress_percent"]==75
    same=save(h,row).json();assert same==row
    for steps,count in [(7999,3),(8000,4),(8000,4),(42,4)]:
        reply=call(h,"put",path()+"/steps",json=dict(expected_reset_generation=0,expected_id=row["id"],expected_revision=row["revision"],steps=steps))
        assert reply.status_code==200
        new=reply.json();assert new["completed_count"]==count
        if steps<=row["steps"]:assert new==row
        row=new
    row=save(h,row,water_completed=False).json()
    assert row["steps"]==8000 and row["completed_count"]==3
    assert save(h).status_code==409
    params=dict(expected_id=row["id"],expected_revision=row["revision"])
    assert call(h,"delete",path(),params=params).status_code==204
    assert call(h,"delete",path(),params=params).status_code==409
    new=save(h,expected_reset_generation=1).json();assert new["id"]!=row["id"]
    assert save(h,row).status_code==409
    summary=call(h,"get","/habits/history").json()
    assert len(summary["week"])==7 and summary["current_streak"]==1
    assert summary["today"]["id"]==new["id"]
    assert call(h,"get",path(),"b").json()["exists"] is False

@pytest.mark.parametrize("change",[
    {"water_completed":1},{"sleep_completed":"true"},{"stretching_completed":None},
    {"steps":8000},{"steps_completed":True},{"user_id":str(uuid4())},
    {"completed_count":4},{"goal_reached":True},{"expected_revision":True},
    {"expected_id":str(uuid4()),"expected_revision":None}])
def test_manual_validation(h,change):
    assert save(h,**change).status_code==422

@pytest.mark.parametrize("steps",[-1,True,1.5,"8000",2147483648])
def test_steps_validation(h,steps):
    assert call(h,"put",path()+"/steps",json=dict(expected_reset_generation=0,expected_id=None,expected_revision=None,steps=steps)).status_code==422

@pytest.mark.parametrize("offset",[-1,1])
def test_today_only(h,offset):
    assert call(h,"put",path(s.gym_today()+timedelta(days=offset)),json=body()).status_code==422
    assert call(h,"get",path(s.gym_today()+timedelta(days=offset))).status_code==200

def test_privacy_and_membership(h):
    assert h[0].get("/api/v1"+path()).status_code==401
    assert h[0].get("/api/v1"+path(),headers={"Authorization":"Bearer invalid"}).status_code==401
    for method,p in [("get",path()),("get","/habits/history"),("put",path())]:
        assert call(h,method,p,"t",**({"json":body()} if method=="put" else {})).status_code==403
    with Session(h[2]) as db:
        from app.admin.model import SportAuthorization
        db.delete(db.get(SportAuthorization, UUID(h[1]["a"]["user"]["id"])))
        db.commit()
    assert call(h,"get",path()).status_code==403

@pytest.mark.parametrize("kind",["create","update","reset","steps_reset"])
def test_concurrent(h,kind):
    row=None if kind=="create" else save(h).json()
    def operation(i):
        if kind=="reset" or (kind=="steps_reset" and i==0):
            r=call(h,"delete",path(),params=dict(expected_id=row["id"],expected_revision=row["revision"]))
        elif kind=="steps_reset":
            r=call(h,"put",path()+"/steps",json=dict(expected_reset_generation=0,expected_id=row["id"],expected_revision=row["revision"],steps=8000))
        else:r=save(h,row,water_completed=False if kind=="update" else True)
        return r.status_code
    with ThreadPoolExecutor(2) as pool: codes=list(pool.map(operation,[0,1]))
    assert sorted(codes)==([201,409] if kind=="create" else [200,409] if kind=="update" else [204,409] if kind=="reset" else sorted(codes))
    if kind=="steps_reset":
        assert sum(c in (200,204) for c in codes)==1 and codes.count(409)==1
    with Session(h[2]) as db:
        rows=list(db.scalars(select(DailyHabit).where(DailyHabit.athlete_id==UUID(h[1]["a"]["user"]["id"]))))
        assert len(rows)<=1

@pytest.mark.parametrize("days,today_reached,expected",[
    ([],False,(0,0)),([1,2,3],False,(3,3)),([1,2,3],True,(4,4)),
    ([2,3],True,(1,2)),([1,3,4,5],False,(1,3))])
def test_streaks(days,today_reached,expected):
    today=date(2027,1,1)
    reached={today-timedelta(days=i) for i in days}
    if today_reached:reached.add(today)
    assert s.streaks(reached,today)==expected

@pytest.mark.parametrize("count",range(5))
def test_progress(count):
    class R:
        id=uuid4();revision=1;created_at=updated_at=datetime.now(timezone.utc)
        water_completed=count>=1;sleep_completed=count>=2;stretching_completed=count>=3
        steps=8000 if count==4 else 0
    r=s.response(date.today(),R())
    assert r.completed_count==count and r.progress_percent==count*25 and r.goal_reached==(count>=3)

def test_history_reset_and_day_rollover(h,monkeypatch):
    today=date(2027,1,1);monkeypatch.setattr(s,"gym_today",lambda:today)
    for i in range(4):
        monkeypatch.setattr(s,"gym_today",lambda i=i:today-timedelta(days=i))
        assert save(h).status_code==201
    monkeypatch.setattr(s,"gym_today",lambda:today)
    summary=call(h,"get","/habits/history").json()
    assert summary["current_streak"]==4 and summary["best_streak"]==4
    assert summary["week"][0]["date"]=="2026-12-28" and summary["week"][-1]["state"]=="FUTURE"
    row=summary["today"]
    assert call(h,"delete",path(),params=dict(expected_id=row["id"],expected_revision=row["revision"])).status_code==204
    summary=call(h,"get","/habits/history").json()
    assert summary["current_streak"]==3 and summary["best_streak"]==3
    assert len(summary["history"])==3
    monkeypatch.setattr(s,"gym_today",lambda:today+timedelta(days=1))
    assert save(h,row).status_code==409
    assert call(h,"put",path(today),json=body(row)).status_code==422

def test_sql_constraints_and_migration(h):
    _,members,engine=h
    aid=UUID(members["a"]["user"]["id"])
    for values in [dict(steps=-1),dict(revision=0)]:
        with Session(engine) as db:
            db.add(DailyHabit(athlete_id=aid,habit_date=s.gym_today(),**values))
            with pytest.raises(IntegrityError):db.flush()
            db.rollback()
    row=save(h).json()
    with Session(engine) as db:
        db.add(DailyHabit(athlete_id=aid,habit_date=s.gym_today()))
        with pytest.raises(IntegrityError):db.flush()
        db.rollback()
    with engine.connect() as c:
        tx=c.begin()
        cfg=Config("alembic.ini");cfg.attributes["connection"]=c
        with pytest.raises(RuntimeError, match="would lose administrative data or assigned folios"):
            command.downgrade(cfg, "e604reviews01")
        assert c.scalar(select(DailyHabit.id).where(DailyHabit.id == UUID(row["id"]))) == UUID(row["id"])
        tx.rollback()
    with engine.connect() as c:
        tx=c.begin()
        schema="habits_"+uuid4().hex
        c.execute(text('CREATE SCHEMA "'+schema+'"'))
        c.execute(text('SET LOCAL search_path TO "'+schema+'"'))
        cfg=Config("alembic.ini");cfg.attributes["connection"]=c
        command.upgrade(cfg,"head");command.downgrade(cfg,"e604reviews01");command.upgrade(cfg,"head");command.check(cfg)
        tx.rollback()

def test_tcp(h):
    import json,socket,threading,time,uvicorn
    from urllib.request import Request,urlopen
    from app.main import app
    sock=socket.socket();sock.bind(("127.0.0.1",0))
    port=sock.getsockname()[1]
    server=uvicorn.Server(uvicorn.Config(app,log_level="critical",access_log=False))
    worker=threading.Thread(target=server.run,kwargs={"sockets":[sock]},daemon=True);worker.start()
    try:
        for _ in range(100):
            if server.started:break
            time.sleep(.02)
        assert server.started
        def req(method,data=None):
            request=Request(f"http://127.0.0.1:{port}/api/v1"+path(),method=method,
                data=json.dumps(data).encode() if data else None,
                headers={"Authorization":"Bearer "+h[1]["a"]["access_token"],"Content-Type":"application/json"})
            with urlopen(request,timeout=10) as r:return r.status,json.load(r)
        assert req("GET")[1]["exists"] is False
        status,row=req("PUT",body());assert status==201
        assert req("GET")[1]==row
        assert req("PUT",body(row,water_completed=False))[1]["completed_count"]==2
    finally:
        server.should_exit=True;worker.join(10);sock.close()
