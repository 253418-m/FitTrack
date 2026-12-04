"""Focused R3.1.1 regressions on invitation-owned PostgreSQL fixtures."""
from concurrent.futures import ThreadPoolExecutor
from datetime import timedelta, datetime, timezone
from types import SimpleNamespace
from uuid import UUID
import pytest
from sqlalchemy import text, event
from sqlalchemy.exc import IntegrityError, SQLAlchemyError
from sqlalchemy.orm import Session
from app.coaching import service as s
from app.routines.model import Routine
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym, call, link
from tests.test_routines_postgres import assigned, create


@pytest.mark.parametrize("stamp,reason,valid",[
    (True,None,False),(False,"RELATIONSHIP_ENDED",False),
    (True,"INVALID",False),(False,None,True),(True,"RELATIONSHIP_ENDED",True)])
def test_cancel_sql(assigned,stamp,reason,valid):
    g,_=assigned;r=create(assigned)
    with Session(g[2]) as db:
        def update():
            db.execute(text("UPDATE routines SET cancelled_at=:stamp,cancellation_reason=:reason WHERE id=:id"),
                {"stamp":datetime.now(timezone.utc) if stamp else None,"reason":reason,"id":UUID(r["id"])})
        if valid:
            update();db.flush()
        else:
            with pytest.raises(IntegrityError):update()
        db.rollback()


def test_cancel_timestamp_utc_and_deleted_distinct(assigned):
    from app.routines.schemas import RoutineResponse
    g,rel=assigned;r=create(assigned)
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    response=call(g,"get","/routines/"+r["id"],"t").json()
    assert response["cancelled_at"].endswith("Z") and response["status"]=="CANCELLED"
    parsed=RoutineResponse.model_validate(response)
    moved=parsed.model_copy(update={"cancelled_at":datetime.now(timezone(timedelta(hours=5)))})
    normalized=RoutineResponse.model_validate(moved.model_dump())
    assert normalized.cancelled_at.utcoffset()==timedelta(0)
    with Session(g[2]) as db:assert db.get(Routine,UUID(r["id"])).deleted_at is None


def test_past_missed_preserved(assigned,monkeypatch):
    from app.routines import service
    g,rel=assigned;r=create(assigned)
    today=service.gym_today()
    monkeypatch.setattr(service,"gym_today",lambda:today+timedelta(days=1))
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    result=call(g,"get","/routines/"+r["id"],"t").json()
    assert result["status"]=="MISSED" and result["cancelled_at"] is None
    assert result["exercises"]==r["exercises"] and result["revision"]==r["revision"]


def test_failed_change_preserves_routine(assigned,monkeypatch):
    g,rel=assigned;r=create(assigned)
    original=s.relationship_response
    def fail(db,item):
        if str(item.id)!=rel["id"]:raise ValueError("QA rollback")
        return original(db,item)
    monkeypatch.setattr(s,"relationship_response",fail)
    with Session(g[2]) as db:
        with pytest.raises(ValueError):
            s.assign(db,UUID(rel["athlete"]["id"]),UUID(g[1]["u"]["user"]["id"]),UUID(rel["id"]))
        db.rollback()
    assert call(g,"get","/coaching/me").json()["relationship"]["id"]==rel["id"]
    with Session(g[2]) as db:
        item=db.get(Routine,UUID(r["id"]))
        assert item.cancelled_at is None and item.cancellation_reason is None
        assert item.revision==r["revision"] and len(item.exercises)==2


def test_capacity_single_statement_and_profile_missing(gym):
    from app.core.errors import ApiError
    from app.invitations.service import deactivate_user
    statements=[]
    def record(conn,cursor,statement,parameters,context,many):statements.append(statement)
    event.listen(gym[2],"before_cursor_execute",record)
    try:
        with Session(gym[2]) as db:
            value=s.capacity(db,UUID(gym[1]["t"]["user"]["id"]))
            assert len(statements)==1
            assert value["capacity_available"]==value["capacity_total"]-value["capacity_occupied"]
            statements.clear()
            assert s.profile(db,UUID(gym[1]["t"]["user"]["id"])).id
            assert len(statements)==1
    finally:event.remove(gym[2],"before_cursor_execute",record)
    with Session(gym[2]) as db:
        deactivate_user(db,UUID(gym[1]["t"]["user"]["id"]));db.commit()
    assert call(gym,"get","/trainers/"+gym[1]["t"]["user"]["id"]).status_code==404


def test_capacity_during_concurrent_change(gym):
    rel=link(gym)
    def change():
        return call(gym,"post","/coaching/relationships/change",json={
            "trainer_id":gym[1]["u"]["user"]["id"],"expected_relationship_id":rel["id"]}).status_code
    def read():
        for _ in range(15):
            for row in call(gym,"get","/trainers").json():
                assert row["capacity_available"]==row["capacity_total"]-row["capacity_occupied"]
                assert row["capacity_available"]>=0
    with ThreadPoolExecutor(2) as pool:
        mutation=pool.submit(change);reads=pool.submit(read)
        assert mutation.result()==200
        reads.result()


@pytest.mark.parametrize("failure",[False,True])
def test_cli_prints_only_after_commit(monkeypatch,capsys,failure):
    from app import gym_admin
    from uuid import uuid4
    state={"committed":False,"rollback":False}
    class FakeSession:
        def __init__(self,*a,**kw):self.info={}
        def __enter__(self):return self
        def __exit__(self,kind,*args):
            if kind:state["rollback"]=True
        def begin(self):return self
        def commit(self):
            assert capsys.readouterr().out==""
            if failure:raise SQLAlchemyError("QA")
            state["committed"]=True
    monkeypatch.setattr(gym_admin,"Session",FakeSession)
    monkeypatch.setattr(gym_admin,"Settings",lambda:SimpleNamespace(database_url=SimpleNamespace(get_secret_value=lambda:"test")))
    from contextlib import nullcontext
    monkeypatch.setattr(gym_admin, "isolated_url", lambda _: SimpleNamespace(database="fittrack_test"))
    monkeypatch.setattr(gym_admin, "verify_isolation", lambda *_: None)
    monkeypatch.setattr(gym_admin, "create_engine", lambda *a, **kw: SimpleNamespace(
        connect=lambda: nullcontext(object()), dispose=lambda: None,
    ))
    monkeypatch.setattr(s,"trainer",lambda *a:None)
    monkeypatch.setattr(s,"set_capacity",lambda *a:{"capacity_total":10})
    monkeypatch.setattr("sys.argv",["gym_admin","trainer-capacity",str(uuid4()),"--set","10"])
    if failure:
        with pytest.raises(SystemExit) as error:gym_admin.main()
        assert error.value.code==1 and state["rollback"]
        assert capsys.readouterr().out==""
    else:
        gym_admin.main()
        assert state["committed"] and "capacity_total" in capsys.readouterr().out


def test_corrective_migration_roundtrip(database):
    from alembic import command
    from alembic.config import Config
    from uuid import uuid4

    _,engine,_=database
    with engine.connect() as connection:
        tx=connection.begin()
        try:
            assert connection.scalar(text("select current_database()"))=="fittrack_test"
            schema = "corrective_" + uuid4().hex
            connection.execute(text(f'CREATE SCHEMA "{schema}"'))
            connection.execute(text(f'SET LOCAL search_path TO "{schema}"'))
            cfg=Config("alembic.ini");cfg.attributes["connection"]=connection
            command.upgrade(cfg,"h608push01")
            command.downgrade(cfg,"d603direct01")
            command.upgrade(cfg,"head")
            command.check(cfg)
        finally:tx.rollback()
