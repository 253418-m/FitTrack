"""v6.1 race and cancellation regressions, isolated invited fixtures."""
from uuid import UUID
from concurrent.futures import ThreadPoolExecutor
import pytest
from sqlalchemy.orm import Session
from sqlalchemy import select,text
from sqlalchemy.exc import IntegrityError
from app.coaching.service import set_capacity,admin_end
from app.coaching.model import TrainerCapacity,CoachingAudit
from app.invitations.service import deactivate_user
from tests.test_auth_postgres import database,api
from tests.test_coaching_postgres import gym,call,send,link
from tests.test_routines_postgres import assigned,create,body,update_body


@pytest.mark.parametrize("operation",["deactivate","reduce"])
def test_assignment_race(gym,operation):
    tid=UUID(gym[1]["t"]["user"]["id"])
    def run(i):
        if not i:return send(gym).status_code
        with Session(gym[2]) as db:
            try:
                if operation=="deactivate":deactivate_user(db,tid)
                else:set_capacity(db,tid,0)
                db.commit()
                return 200
            except Exception as error:
                from app.core.errors import ApiError
                if not isinstance(error,ApiError):raise
                db.rollback()
                return error.status_code if hasattr(error,"status_code") else 409
    with ThreadPoolExecutor(2) as pool:results=list(pool.map(run,[0,1]))
    assert results[0] in (201,403,404,409)
    with Session(gym[2]) as db:
        from app.coaching.model import TrainerAthlete
        occupied=len(list(db.scalars(select(TrainerAthlete).where(TrainerAthlete.trainer_id==tid,TrainerAthlete.ended_at.is_(None)))))
        assert occupied<=db.get(TrainerCapacity,tid).capacity
        if operation=="deactivate":assert occupied==0


@pytest.mark.parametrize("mutation",["complete","edit"])
def test_end_routine_race(assigned,mutation):
    g,rel=assigned
    r=create(assigned)
    def run(i):
        if i:return call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code
        if mutation=="complete":return call(g,"post","/routines/"+r["id"]+"/complete").status_code
        return call(g,"put","/routines/"+r["id"],"t",json=update_body(r)).status_code
    with ThreadPoolExecutor(2) as pool:result=list(pool.map(run,[0,1]))
    assert result[1]==200 and result[0] in (200,404,409)
    from app.routines.model import Routine
    with Session(g[2]) as db:
        x=db.get(Routine,UUID(r["id"]))
        assert not (x.cancelled_at and x.completion)


def test_cancel_preserves_completed_and_past(assigned,monkeypatch):
    g,rel=assigned
    done=create(assigned)
    assert call(g,"post","/routines/"+done["id"]+"/complete").status_code==200
    future=create(assigned,1)
    from app.routines import service
    today=service.gym_today()
    monkeypatch.setattr(service,"gym_today",lambda:today)
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    assert call(g,"get","/routines/"+done["id"],"t").json()["status"]=="COMPLETED"
    canceled=call(g,"get","/routines/"+future["id"],"t").json()
    assert canceled["status"]=="CANCELLED" and canceled["revision"]==2
    assert len(canceled["exercises"])==2
    link(g)
    assert call(g,"post","/routines","t",json=body(g)).status_code==409
    assert call(g,"post","/routines","t",json=body(g,1)).status_code==201


@pytest.mark.parametrize("level",["Principiante","Intermedio","Avanzado","Libre"])
def test_difficulty_api_sql(assigned,level):
    g,_=assigned
    response=call(g,"post","/routines","t",json=body(g)|{"level":level})
    assert response.status_code==(422 if level=="Libre" else 201)
    if level!="Libre":
        with Session(g[2]) as db:
            with pytest.raises(IntegrityError):
                db.execute(text("update routines set level='Libre' where id=:id"),{"id":UUID(response.json()["id"])})
            db.rollback()
