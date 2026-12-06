"""Real PostgreSQL tests: all data owned by invitation fixtures."""
from datetime import datetime, date, timedelta, timezone
from concurrent.futures import ThreadPoolExecutor
from uuid import UUID, uuid4
import pytest
from sqlalchemy import delete, select, text
from sqlalchemy.orm import Session
from sqlalchemy.exc import IntegrityError
from alembic import command
from alembic.config import Config
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym, call, link, send
from app.routines.model import Routine, Exercise, RoutineCompletion
from app.routines import service as s
from tests.legacy_accounts import deactivate_user

@pytest.fixture
def assigned(gym):
    relationship=link(gym)
    try:
        yield gym,relationship
    finally:
        with Session(gym[2]) as db:
            ids=list(db.scalars(select(Routine.id).where(Routine.athlete_id.in_([UUID(m["user"]["id"]) for m in gym[1].values()]))))
            db.execute(delete(RoutineCompletion).where(RoutineCompletion.routine_id.in_(ids)))
            db.execute(delete(Exercise).where(Exercise.routine_id.in_(ids)))
            db.execute(delete(Routine).where(Routine.id.in_(ids)))
            db.commit()

def body(gym, days=0):
    return dict(athlete_id=gym[1]["a"]["user"]["id"], scheduled_date=str(s.gym_today()+timedelta(days=days)),
        name="Pierna",muscle_group="Pierna",level="Intermedio",duration_minutes=45,
        exercises=[dict(name="Sentadillas",sets=3,repetitions=12,position=0),dict(name="Zancadas",sets=3,repetitions=10,position=1)])

def create(assigned, days=0):
    r=call(assigned[0],"post","/routines","t",json=body(assigned[0],days))
    assert r.status_code==201,r.text
    return r.json()

def update_body(item):
    return {k:item[k] for k in ["scheduled_date","name","muscle_group","level","duration_minutes"]} | {"expected_revision":item["revision"],"exercises":[{k:e[k] for k in ["name","sets","repetitions","position"]} for e in item["exercises"]]}

def test_create_list_detail_filters(assigned):
    g,_=assigned
    assert call(g,"get","/routines").json()==[]
    r=create(assigned)
    assert r["status"]=="PENDING" and r["revision"]==1
    assert [e["position"] for e in r["exercises"]]==[0,1]
    for who in ["a","t"]:
        assert call(g,"get","/routines/"+r["id"],who).json()==r
        assert call(g,"get","/routines",who,params={"scheduled_date":r["scheduled_date"]}).json()==[r]
    assert call(g,"get","/routines","t",params={"athlete_id":g[1]["b"]["user"]["id"]}).json()==[]
    assert call(g,"get","/routines","a",params={"athlete_id":g[1]["a"]["user"]["id"]}).status_code==403
    assert set(r["athlete"])=={"id","name","username"}

@pytest.mark.parametrize("change",[
    {"exercises":[]},{"name":" "},{"duration_minutes":0},{"duration_minutes":True},
    {"trainer_id":str(uuid4())},{"scheduled_date":"2026-11-28T00:00:00Z"},
    {"exercises":[{"name":"x","sets":0,"repetitions":1,"position":0}]},
    {"exercises":[{"name":"x","sets":1,"repetitions":1,"position":1}]},
    {"exercises":[{"name":"x","sets":1,"repetitions":1,"position":0}]*2},
])
def test_validation(assigned,change):
    g,_=assigned
    assert call(g,"post","/routines","t",json=body(g)|change).status_code==422

def test_create_keeps_civil_date_and_accepts_numeric_limits(assigned):
    g, _ = assigned
    payload = body(g, 2)
    payload["exercises"][0].update(sets=100, repetitions=1000)
    payload["exercises"][1].update(sets=5, repetitions=9)
    result = call(g, "post", "/routines", "t", json=payload)
    assert result.status_code == 201
    assert result.json()["scheduled_date"] == payload["scheduled_date"]
    assert [(e["sets"], e["repetitions"]) for e in result.json()["exercises"]] == [(100, 1000), (5, 9)]


def test_edit_delete_revision_and_date_release(assigned):
    g,_=assigned
    r=create(assigned)
    u=update_body(r);u["name"]="Nueva";u["exercises"]=u["exercises"][:1]
    edited=call(g,"put","/routines/"+r["id"],"t",json=u)
    assert edited.status_code==200 and len(edited.json()["exercises"])==1
    assert edited.json()["revision"]==2
    assert call(g,"put","/routines/"+r["id"],"t",json=u).json()["error"]["code"]=="VERSION_CONFLICT"
    assert call(g,"delete","/routines/"+r["id"],"t",params={"expected_revision":1}).status_code==409
    assert call(g,"delete","/routines/"+r["id"],"t",params={"expected_revision":2}).status_code==204
    assert call(g,"get","/routines/"+r["id"]).status_code==404
    assert create(assigned)["id"]!=r["id"]
    with Session(g[2]) as db: assert db.get(Routine,UUID(r["id"])).deleted_at is not None

def test_completion_idempotent_and_immutable(assigned):
    g,_=assigned;r=create(assigned)
    path="/routines/"+r["id"]
    forbidden=call(g,"post",path+"/complete","t")
    assert forbidden.status_code==403
    assert "X-Routine-Completion-Created" not in forbidden.headers
    first=call(g,"post",path+"/complete")
    second=call(g,"post",path+"/complete")
    assert first.status_code==second.status_code==200
    assert first.headers["X-Routine-Completion-Created"]=="true"
    assert second.headers["X-Routine-Completion-Created"]=="false"
    assert first.json()==second.json()
    assert first.json()["revision"]==r["revision"]+1
    assert first.json()["status"]=="COMPLETED"
    occupied = call(g, "post", "/routines", "t", json=body(g))
    assert occupied.status_code == 409
    assert occupied.json()["error"]["code"] == "ROUTINE_DATE_CONFLICT"
    assert call(g,"put",path,"t",json=update_body(first.json())).json()["error"]["code"]=="ROUTINE_NOT_EDITABLE"
    assert call(g,"delete",path,"t",params={"expected_revision":2}).json()["error"]["code"]=="ROUTINE_NOT_DELETABLE"
    with Session(g[2]) as db: assert len(list(db.scalars(select(RoutineCompletion).where(RoutineCompletion.routine_id==UUID(r["id"])))))==1

def test_individual_exercise_progress_is_idempotent_and_preserves_history(assigned):
    gym, _ = assigned
    item = create(assigned)
    path = "/routines/" + item["id"]
    first, last = item["exercises"]
    def mark(exercise, who="a"):
        return call(gym, "put", f"{path}/exercises/{exercise}/complete", who)
    assert mark(first["id"], "t").status_code == 403
    assert mark(first["id"], "b").status_code == 404
    assert mark(uuid4()).status_code == 404
    partial = mark(first["id"])
    assert partial.status_code == 200 and partial.headers["X-Routine-Completion-Created"] == "false"
    assert partial.json()["status"] == "PENDING" and partial.json()["completed_at"] is None
    assert partial.json()["exercises"][0]["completed_at"]
    assert partial.json()["exercises"][1]["completed_at"] is None
    assert mark(first["id"]).json() == partial.json()
    edited = call(gym, "put", path, "t", json=update_body(partial.json()) | {"name": "Título actualizado"})
    assert edited.status_code == 200 and edited.json()["exercises"][0] == partial.json()["exercises"][0]
    other = edited.json()["exercises"][1]["id"]
    with ThreadPoolExecutor(2) as executor:
        replies = list(executor.map(lambda _: mark(other), range(2)))
    assert all(reply.status_code == 200 and reply.json()["status"] == "COMPLETED" for reply in replies)
    assert sorted(reply.headers["X-Routine-Completion-Created"] for reply in replies) == ["false", "true"]
    assert all(exercise["completed_at"] for exercise in replies[0].json()["exercises"])


def test_future_or_cancelled_routine_does_not_accept_exercises(assigned):
    gym, relationship = assigned
    future = create(assigned, days=1)
    path = f"/routines/{future['id']}/exercises/{future['exercises'][0]['id']}/complete"
    assert call(gym, "put", path).status_code == 409
    assert call(gym, "post", f"/coaching/relationships/{relationship['id']}/end").status_code == 200
    assert call(gym, "put", path).status_code == 404
    assert call(gym, "get", "/routines/" + future["id"], "t").json()["status"] == "CANCELLED"


@pytest.mark.parametrize("days",[-1,1])
def test_completion_dates(assigned,days,monkeypatch):
    g,_=assigned
    if days<0:
        assert call(g,"post","/routines","t",json=body(g,-1)).status_code==409
        r=create(assigned)
        original=s.gym_today()
        monkeypatch.setattr(s,"gym_today",lambda:original+timedelta(days=1))
    else:r=create(assigned,1)
    assert call(g,"post","/routines/"+r["id"]+"/complete").status_code==409

@pytest.mark.parametrize("who",["b","u"])
def test_foreign_resource_hidden(assigned,who):
    g,_=assigned;r=create(assigned)
    assert call(g,"get","/routines/"+r["id"],who).status_code==404
    assert call(g,"post","/routines/"+r["id"]+"/complete",who).status_code in (403,404)

def test_history_new_link_not_reactivated(assigned):
    g,rel=assigned;r=create(assigned,1)
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    assert call(g,"get","/routines").json()==[]
    assert call(g,"get","/routines/"+r["id"],"t").status_code==200
    assert call(g,"put","/routines/"+r["id"],"t",json=update_body(r)).status_code==409
    assert link(g)["id"]!=rel["id"]
    assert call(g,"get","/routines").json()==[]
    assert call(g,"get","/routines/"+r["id"],"t").json()["status"]=="CANCELLED"
    replacement = call(g, "post", "/routines", "t", json=body(g,1))
    assert replacement.status_code == 201
    assert replacement.json()["id"] != r["id"]
    assert replacement.json()["scheduled_date"] == r["scheduled_date"]

@pytest.mark.parametrize("key",["a","t"])
def test_deactivation(assigned,key):
    g,_=assigned;r=create(assigned)
    with Session(g[2]) as db:
        deactivate_user(db,UUID(g[1][key]["user"]["id"]));db.commit()
    assert call(g,"post","/routines/"+r["id"]+"/complete").status_code in (401,404)
    assert call(g,"post","/routines","t",json=body(g,1)).status_code in (401,409)

@pytest.mark.parametrize("kind",["create","edit","complete","edit_complete","delete_complete","end_create","deactivate_create"])
def test_races(assigned,kind):
    g,rel=assigned
    r=None if kind in ("create","end_create","deactivate_create") else create(assigned)
    def run(i):
        if kind=="complete":return call(g,"post","/routines/"+r["id"]+"/complete")
        if kind=="deactivate_create" and i:
            with Session(g[2]) as db: deactivate_user(db,UUID(g[1]["a"]["user"]["id"]));db.commit()
            return 200
        if kind=="end_create" and i:return call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code
        if kind in ("create","end_create","deactivate_create"):return call(g,"post","/routines","t",json=body(g)).status_code
        if kind in ("edit_complete","delete_complete") and i:return call(g,"post","/routines/"+r["id"]+"/complete").status_code
        if kind=="delete_complete":return call(g,"delete","/routines/"+r["id"],"t",params={"expected_revision":1}).status_code
        return call(g,"put","/routines/"+r["id"],"t",json=update_body(r)).status_code
    with ThreadPoolExecutor(max_workers=2) as pool: results=list(pool.map(run,[0,1]))
    if kind=="create":assert sorted(results)==[201,409]
    elif kind=="edit":assert sorted(results)==[200,409]
    elif kind=="complete":
        assert [x.status_code for x in results]==[200,200]
        assert sorted(x.headers["X-Routine-Completion-Created"] for x in results)==["false","true"]
        assert results[0].json()==results[1].json()
        assert results[0].json()["revision"]==r["revision"]+1
    else: assert all(x in (200,201,204,401,403,404,409) for x in results)
    with Session(g[2]) as db:
        records=list(db.scalars(select(Routine).where(Routine.athlete_id==UUID(g[1]["a"]["user"]["id"]))))
        assert len(records)<=1
        if records:
            assert not (records[0].deleted_at and records[0].completion)

def test_failed_completion_commit_has_no_receipt(assigned, monkeypatch):
    g, _ = assigned
    item = create(assigned)
    path = "/routines/" + item["id"] + "/complete"

    def fail_commit(self):
        raise IntegrityError("simulated commit failure", None, ValueError("test"))

    with monkeypatch.context() as patch:
        patch.setattr(Session, "commit", fail_commit)
        failed = call(g, "post", path)
    assert failed.status_code == 503
    assert "X-Routine-Completion-Created" not in failed.headers
    with Session(g[2]) as db:
        row = db.get(Routine, UUID(item["id"]))
        assert row.completion is None
        assert row.revision == item["revision"]
    assert call(g, "post", path).headers["X-Routine-Completion-Created"] == "true"


def test_rollback_exercise_failure(assigned,monkeypatch):
    g,_=assigned;r=create(assigned)
    original=s.Exercise
    def broken(**kw):return original(**(kw|{"sets":0}))
    monkeypatch.setattr(s,"Exercise",broken)
    assert call(g,"put","/routines/"+r["id"],"t",json=update_body(r)).status_code==503
    with Session(g[2]) as db:
        item=db.get(Routine,UUID(r["id"]))
        assert item.revision==1 and len(item.exercises)==2 and all(e.sets==3 for e in item.exercises)

def test_database_identity_and_unique_constraints(assigned):
    g,_=assigned;r=create(assigned)
    with Session(g[2]) as db:
        db.execute(text("SAVEPOINT bad_identity"))
        with pytest.raises(IntegrityError):
            db.execute(text("UPDATE routines SET athlete_id=:other WHERE id=:id"),{"id":UUID(r["id"]),"other":UUID(g[1]["b"]["user"]["id"])})
        db.rollback()

def test_auth_and_relationship(assigned):
    g,_=assigned
    assert g[0].get("/api/v1/routines").status_code==401
    assert g[0].get("/api/v1/routines",headers={"Authorization":"Bearer invalid"}).status_code==401
    assert call(g,"post","/routines",json=body(g)).status_code==403
    assert call(g,"post","/routines","u",json=body(g)).status_code==409

def test_timezone_boundary():
    assert s.gym_today(datetime(2026,11,29,5,59,tzinfo=timezone.utc))==date(2026,11,28)
    assert s.gym_today(datetime(2026,11,29,6,0,tzinfo=timezone.utc))==date(2026,11,29)

def test_derived_status(assigned,monkeypatch):
    g,_=assigned;r=create(assigned,1)
    assert r["status"]=="SCHEDULED"
    today=s.gym_today()
    monkeypatch.setattr(s,"gym_today",lambda:today+timedelta(days=2))
    assert call(g,"get","/routines/"+r["id"]).json()["status"]=="MISSED"

def test_migration_roundtrip_schema(database):
    _,engine,_=database
    with engine.connect() as c:
        tx=c.begin()
        try:
            assert c.scalar(text("select current_database()"))=="fittrack_test"
            schema="routines_"+uuid4().hex
            c.execute(text('CREATE SCHEMA "'+schema+'"'))
            c.execute(text('SET LOCAL search_path TO "'+schema+'"'))
            cfg=Config("alembic.ini");cfg.attributes["connection"]=c
            command.upgrade(cfg,"b601coaching01")
            command.upgrade(cfg,"head")
            assert c.scalar(text("select version_num from alembic_version"))=="p10b1_exercises"
            command.check(cfg)
            with pytest.raises(RuntimeError,match="Downgrade bloqueado"):
                command.downgrade(cfg,"b601coaching01")
            # Corrective d603direct02 may have been safely relaxed before the historical boundary blocks.
            command.upgrade(cfg,"head")
            command.check(cfg)
        finally:tx.rollback()

def test_completion_rejects_client_body(assigned):
    g,_=assigned;r=create(assigned)
    assert call(g,"post","/routines/"+r["id"]+"/complete",json={"completed_at":"2000-01-01"}).status_code==422

def test_expired_jwt_and_membership(assigned):
    import jwt
    from app.core.config import Settings
    from app.admin.model import SportAuthorization
    g,_=assigned
    now=datetime.now(timezone.utc)
    token=jwt.encode({"sub":g[1]["a"]["user"]["id"],"iat":now-timedelta(hours=2),"exp":now-timedelta(hours=1),"iss":"fittrack-api","aud":"fittrack-clients"},Settings().jwt_secret_key.get_secret_value(),algorithm="HS256")
    assert g[0].get("/api/v1/routines",headers={"Authorization":"Bearer "+token}).status_code==401
    with Session(g[2]) as db:
        db.delete(db.get(SportAuthorization, UUID(g[1]["a"]["user"]["id"])))
        db.commit()
    assert call(g,"get","/routines").json()["error"]["code"]=="MEMBERSHIP_REQUIRED"

def test_database_date_uniqueness_without_service(assigned):
    g,_=assigned;r=create(assigned)
    with Session(g[2]) as db:
        original=db.get(Routine,UUID(r["id"]))
        clone=Routine(trainer_athlete_id=original.trainer_athlete_id,athlete_id=original.athlete_id,
            scheduled_date=original.scheduled_date,name="Duplicate",muscle_group="x",level="x",duration_min=1)
        db.add(clone)
        with pytest.raises(IntegrityError):db.commit()
        db.rollback()
