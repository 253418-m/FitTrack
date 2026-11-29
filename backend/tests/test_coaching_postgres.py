"""P01 integration: real PostgreSQL, only fixture-owned invited accounts."""
from concurrent.futures import ThreadPoolExecutor
from uuid import UUID, uuid4
import pytest
from sqlalchemy import select, delete, text
from sqlalchemy.orm import Session
from alembic import command
from alembic.config import Config
from tests.test_auth_postgres import database, api, payload, register
from app.coaching.model import TrainerRequest, TrainerAthlete
from app.invitations.service import deactivate_user
from app.users.model import User


@pytest.fixture
def gym(api):
    client, ids, engine = api
    members = {}
    for key, role in [("a", "ATHLETE"), ("b", "ATHLETE"), ("t", "TRAINER"), ("u", "TRAINER")]:
        suffix = uuid4().hex[:10]
        members[key] = register(client, ids, payload("p01_"+suffix, suffix+"@example.com", role, "P01 "+key+" "+suffix))
    try:
        yield client, members, engine
    finally:
        with Session(engine) as db:
            from app.coaching.reviews import TrainerReview
            db.execute(delete(TrainerReview).where(TrainerReview.athlete_id.in_(ids)))
            db.execute(delete(TrainerAthlete).where(TrainerAthlete.athlete_id.in_(ids)))
            db.execute(delete(TrainerRequest).where(TrainerRequest.athlete_id.in_(ids)))
            db.commit()


def headers(m, key):
    return {"Authorization": "Bearer "+m[key]["access_token"]}


def call(gym, method, path, key="a", **kwargs):
    c, m, _ = gym
    return getattr(c, method)("/api/v1"+path, headers=headers(m,key), **kwargs)


def send(gym,key="a",trainer="t"):
    return call(gym,"post","/coaching/relationships",key,json={"trainer_id":gym[1][trainer]["user"]["id"]})

def link(gym):
    r=send(gym)
    assert r.status_code==201,r.text
    return r.json()

@pytest.mark.parametrize("query",[None,"name","username","uuid","at"])
def test_catalog(gym,query):
    t=gym[1]["t"]["user"]
    q={"name":t["name"],"username":t["username"][4:],"uuid":t["id"],"at":" @"+t["username"]+" "}.get(query)
    r=call(gym,"get","/trainers",params={} if q is None else {"query":q})
    assert r.status_code == 200
    assert (t["id"] in [p["id"] for p in r.json()]) == (query != "uuid")
    for p in r.json():
        assert "email" not in p and p["rating_average"] is None and p["review_count"]==0

def test_capacity_and_filters(gym):
    from app.coaching.service import set_capacity
    t=UUID(gym[1]["t"]["user"]["id"])
    assert call(gym,"get","/coaching/capacity","t").json()["capacity_total"]==10
    assert call(gym,"get","/coaching/capacity").status_code==403
    with Session(gym[2]) as db:set_capacity(db,t,0);db.commit()
    assert send(gym).json()["error"]["code"]=="TRAINER_CAPACITY_FULL"
    assert call(gym,"get","/trainers/"+str(t)).status_code==200
    assert str(t) not in [x["id"] for x in call(gym,"get","/trainers",params={"available_only":True}).json()]

def test_assignment_change_and_history(gym):
    r=link(gym)
    assert send(gym).status_code==409
    change={"trainer_id":gym[1]["u"]["user"]["id"],"expected_relationship_id":r["id"]}
    new=call(gym,"post","/coaching/relationships/change",json=change)
    assert new.status_code==200 and new.json()["id"]!=r["id"]
    assert call(gym,"post","/coaching/relationships/change",json=change).json()["error"]["code"]=="VERSION_CONFLICT"
    assert call(gym,"post","/coaching/relationships/"+new.json()["id"]+"/end","u").status_code==403
    assert call(gym,"post","/coaching/relationships/"+new.json()["id"]+"/end").status_code==200

def test_change_failure_and_reduction(gym):
    from app.coaching.service import set_capacity
    from app.core.errors import ApiError
    r=link(gym)
    with Session(gym[2]) as db:
        with pytest.raises(ApiError):set_capacity(db,UUID(r["trainer"]["id"]),0)
        db.rollback()
        set_capacity(db,UUID(gym[1]["u"]["user"]["id"]),0);db.commit()
    for target,code in [(r["trainer"]["id"],"ACTIVE_RELATIONSHIP_EXISTS"),(gym[1]["u"]["user"]["id"],"TRAINER_CAPACITY_FULL")]:
        x=call(gym,"post","/coaching/relationships/change",json={"trainer_id":target,"expected_relationship_id":r["id"]})
        assert x.json()["error"]["code"]==code
        assert call(gym,"get","/coaching/me").json()["relationship"]["id"]==r["id"]

@pytest.mark.parametrize("path,method,key",[
    ("/coaching/requests","post","a"),("/coaching/requests/sent","get","a"),
    ("/coaching/requests/received","get","t"),
    ("/coaching/requests/{id}/accept","post","t"),
    ("/coaching/requests/{id}/reject","post","t"),
    ("/coaching/requests/{id}/cancel","post","a")])
def test_retired(gym,path,method,key):
    path=path.replace("{id}",str(uuid4()))
    assert call(gym,method,path,key).status_code==410
    assert getattr(gym[0],method)("/api/v1"+path).status_code==401
    assert call(gym,method,path,"t" if key=="a" else "a").status_code==403

@pytest.mark.parametrize("same_athlete",[False,True])
def test_concurrent_assignment(gym,same_athlete):
    from app.coaching.service import set_capacity
    with Session(gym[2]) as db:set_capacity(db,UUID(gym[1]["t"]["user"]["id"]),1);db.commit()
    with ThreadPoolExecutor(2) as pool:
        results=list(pool.map(lambda key:send(gym,key).status_code,["a","a" if same_athlete else "b"]))
    assert sorted(results)==[201,409]

def test_admin_and_deactivation(gym):
    from app.coaching.service import admin_end
    from app.coaching.model import CoachingAudit
    r=link(gym)
    with Session(gym[2]) as db:
        admin_end(db,UUID(r["id"]),"qa-operator","Prueba autorizada");db.commit()
        assert db.scalar(select(CoachingAudit).where(CoachingAudit.relationship_id==UUID(r["id"]))).operator=="qa-operator"
        db.execute(delete(CoachingAudit).where(CoachingAudit.relationship_id==UUID(r["id"])));db.commit()
    r=link(gym)
    with Session(gym[2]) as db:deactivate_user(db,UUID(r["trainer"]["id"]));db.commit()
    assert call(gym,"get","/coaching/me").json()["relationship"] is None

def test_membership_privacy(gym):
    from app.invitations.model import GymInvitation
    uid=UUID(gym[1]["u"]["user"]["id"])
    with Session(gym[2]) as db:
        i=db.scalar(select(GymInvitation).where(GymInvitation.consumed_by==uid))
        i.consumed_by=None;i.consumed_at=None;db.commit()
    assert call(gym,"get","/trainers/"+str(uid)).status_code==404
    assert call(gym,"get","/coaching/capacity","u").status_code==403
    assert call(gym,"get","/trainers/"+gym[1]["a"]["user"]["id"]).status_code==404

def test_change_rollback(gym,monkeypatch):
    from app.coaching import service
    r=link(gym)
    original=service.relationship_response
    def fail(db,item):
        if str(item.id)!=r["id"]:raise RuntimeError("QA rollback")
        return original(db,item)
    with Session(gym[2]) as db:
        monkeypatch.setattr(service,"relationship_response",fail)
        with pytest.raises(RuntimeError):service.assign(db,UUID(r["athlete"]["id"]),UUID(gym[1]["u"]["user"]["id"]),UUID(r["id"]))
        db.rollback()
    assert call(gym,"get","/coaching/me").json()["relationship"]["id"]==r["id"]
