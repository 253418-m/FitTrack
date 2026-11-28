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
            db.execute(delete(TrainerAthlete).where(TrainerAthlete.athlete_id.in_(ids)))
            db.execute(delete(TrainerRequest).where(TrainerRequest.athlete_id.in_(ids)))
            db.commit()


def headers(m, key):
    return {"Authorization": "Bearer "+m[key]["access_token"]}


def call(gym, method, path, key="a", **kwargs):
    c, m, _ = gym
    return getattr(c, method)("/api/v1"+path, headers=headers(m,key), **kwargs)


def send(gym, key="a", trainer="t"):
    return call(gym, "post", "/coaching/requests", key, json={"trainer_id":gym[1][trainer]["user"]["id"]})


def link(gym):
    req = send(gym)
    assert req.status_code == 201
    assert call(gym,"post","/coaching/requests/"+req.json()["id"]+"/accept","t").status_code == 200
    return call(gym,"get","/coaching/me").json()["relationship"]


@pytest.mark.parametrize("query", [None, "name", "username", "uuid", "at"])
def test_catalog(gym, query):
    _, m, _ = gym
    t=m["t"]["user"]
    q={"name":t["name"],"username":t["username"][4:],"uuid":t["id"],"at":" @"+t["username"]+" "}.get(query)
    r=call(gym,"get","/trainers",params={} if q is None else {"query":q})
    assert r.status_code==200
    assert t["id"] in [x["id"] for x in r.json()]
    assert all(set(x)=={"id","name","username"} for x in r.json())


def test_catalog_empty_profile_exclusions(gym):
    assert call(gym,"get","/trainers",params={"query":uuid4().hex}).json()==[]
    assert call(gym,"get","/trainers/"+gym[1]["a"]["user"]["id"]).status_code==404
    r=call(gym,"get","/trainers/"+gym[1]["t"]["user"]["id"])
    assert set(r.json())=={"id","name","username"}
    with Session(gym[2]) as db:
        deactivate_user(db,UUID(gym[1]["t"]["user"]["id"]));db.commit()
    assert call(gym,"get","/trainers/"+gym[1]["t"]["user"]["id"]).status_code==404


def test_legacy_membership_excluded_without_changing_login(gym):
    from app.invitations.model import GymInvitation
    with Session(gym[2]) as db:
        # Only fixture-owned invitation temporarily loses its membership proof.
        item=db.scalar(select(GymInvitation).where(GymInvitation.consumed_by==UUID(gym[1]["t"]["user"]["id"])))
        uid=item.consumed_by
        item.consumed_by=None;item.consumed_at=None;db.commit()
    assert call(gym,"get","/trainers/"+str(uid)).status_code==404
    assert call(gym,"get","/coaching/requests/received","t").status_code==403
    assert call(gym,"get","/users/me","t").status_code==200


def test_pending_and_active_conflicts(gym):
    assert call(gym,"get","/coaching/me").json()=={"relationship":None}
    req=send(gym);assert req.status_code==201
    assert send(gym,trainer="u").json()["error"]["code"]=="PENDING_REQUEST_EXISTS"
    assert len(call(gym,"get","/coaching/requests/sent").json())==1
    assert len(call(gym,"get","/coaching/requests/received","t").json())==1
    assert call(gym,"get","/coaching/requests/sent","b").json()==[]
    assert call(gym,"post","/coaching/requests/"+req.json()["id"]+"/accept","t").status_code==200
    assert send(gym).json()["error"]["code"]=="ACTIVE_RELATIONSHIP_EXISTS"


@pytest.mark.parametrize("action,key", [("reject","t"),("cancel","a")])
def test_resolution(gym,action,key):
    rid=send(gym).json()["id"]
    r=call(gym,"post",f"/coaching/requests/{rid}/{action}",key)
    assert r.status_code==200 and r.json()["resolved_at"]
    assert call(gym,"post",f"/coaching/requests/{rid}/{action}",key).status_code==409
    assert send(gym).status_code==201


@pytest.mark.parametrize("action,key", [("accept","u"),("reject","u"),("cancel","b")])
def test_request_ownership(gym,action,key):
    rid=send(gym).json()["id"]
    assert call(gym,"post",f"/coaching/requests/{rid}/{action}",key).status_code==404


@pytest.mark.parametrize("ending", ["a","t"])
def test_relationship_and_new_history(gym,ending):
    item=link(gym)
    aid=gym[1]["a"]["user"]["id"]
    assert len(call(gym,"get","/coaching/athletes","t").json())==1
    assert call(gym,"get","/coaching/athletes/"+aid,"t").json()["id"]==item["id"]
    assert call(gym,"get","/coaching/athletes/"+aid,"u").status_code==404
    assert call(gym,"post","/coaching/relationships/"+item["id"]+"/end","b").status_code==404
    r=call(gym,"post","/coaching/relationships/"+item["id"]+"/end",ending)
    assert r.status_code==200 and r.json()["end_reason"]=="PARTICIPANT"
    assert call(gym,"get","/coaching/athletes","t").json()==[]
    assert link(gym)["id"]!=item["id"]


@pytest.mark.parametrize("key,path", [("t","/trainers"),("a","/coaching/athletes"),("t","/coaching/me")])
def test_wrong_role(gym,key,path):
    assert call(gym,"get",path,key).status_code==403


def test_invalid_token_and_validation(gym):
    assert gym[0].get("/api/v1/trainers",headers={"Authorization":"Bearer invalid"}).status_code==401
    assert call(gym,"post","/coaching/requests",json={"trainer_id":"invalid"}).status_code==422
    assert call(gym,"post","/coaching/requests",json={"trainer_id":str(uuid4())}).status_code==404


@pytest.mark.parametrize("kind", ["requests","accept","cancel_accept","reject_accept","deactivate_accept"])
def test_concurrent_mutations(gym,kind):
    from fastapi.testclient import TestClient
    from app.main import app
    rid=None
    if kind!="requests":rid=send(gym).json()["id"]
    def run(i):
        if kind=="deactivate_accept" and i==1:
            with Session(gym[2]) as db:
                deactivate_user(db,UUID(gym[1]["a"]["user"]["id"]));db.commit()
            return 200
        path="/coaching/requests"
        key="a"
        body={"trainer_id":gym[1]["t" if i==0 else "u"]["user"]["id"]}
        if kind!="requests":
            action="accept" if i==0 or kind in ("accept","deactivate_accept") else "cancel" if kind=="cancel_accept" else "reject"
            key="a" if action=="cancel" else "t"
            path=f"/coaching/requests/{rid}/{action}";body=None
        with TestClient(app) as c:
            return c.post("/api/v1"+path,headers=headers(gym[1],key),json=body).status_code
    with ThreadPoolExecutor(max_workers=2) as pool: statuses=list(pool.map(run,[0,1]))
    if kind=="requests": assert sorted(statuses)==[201,409]
    elif kind!="deactivate_accept": assert sorted(statuses)==[200,409]
    else:
        assert all(x in (200,401,403,409) for x in statuses)
        with Session(gym[2]) as db:
            assert db.scalar(select(TrainerAthlete.id).where(TrainerAthlete.athlete_id==UUID(gym[1]["a"]["user"]["id"]),TrainerAthlete.ended_at.is_(None))) is None


@pytest.mark.parametrize("key", ["a","t"])
def test_deactivation_ends_and_cancels(gym,key):
    item=link(gym)
    # A trainer can simultaneously have another pending athlete.
    assert send(gym,"b").status_code==201
    with Session(gym[2]) as db:
        deactivate_user(db,UUID(gym[1][key]["user"]["id"]));db.commit()
        relation=db.get(TrainerAthlete,UUID(item["id"]))
        assert relation.end_reason=="ACCOUNT_DEACTIVATED" and relation.ended_by is None
        if key=="t":
            assert not list(db.scalars(select(TrainerRequest).where(TrainerRequest.trainer_id==UUID(gym[1][key]["user"]["id"]),TrainerRequest.status=="PENDING")))
    if key=="t":
        assert send(gym,trainer="u").status_code==201


def test_migration_constraints_and_check(gym):
    with gym[2].connect() as conn:
        assert conn.scalar(text("select current_database()"))=="fittrack_test"
        assert conn.scalar(text("select version_num from alembic_version"))=="c602routines01"
    config=Config("alembic.ini")
    from app.core.config import Settings
    config.attributes["database_url"]=Settings().test_database_url.get_secret_value()
    command.check(config)

def test_end_concurrent_with_new_request(gym):
    item=link(gym)
    def run(i):
        if i==0:
            return call(gym,"post","/coaching/relationships/"+item["id"]+"/end").status_code
        return send(gym,trainer="u").status_code
    with ThreadPoolExecutor(max_workers=2) as pool:
        statuses=list(pool.map(run,[0,1]))
    assert statuses[0]==200 and statuses[1] in (201,409)
    if statuses[1]==409: assert send(gym,trainer="u").status_code==201


def test_database_constraints(gym):
    from sqlalchemy.exc import IntegrityError
    item=link(gym)
    with Session(gym[2]) as db:
        duplicate=TrainerAthlete(athlete_id=UUID(item["athlete"]["id"]),trainer_id=UUID(item["trainer"]["id"]))
        db.add(duplicate)
        with pytest.raises(IntegrityError):db.commit()
        db.rollback()
    # One pending request is enforced even outside the service.
    send(gym,"b")
    with Session(gym[2]) as db:
        db.add(TrainerRequest(athlete_id=UUID(gym[1]["b"]["user"]["id"]),trainer_id=UUID(gym[1]["u"]["user"]["id"])))
        with pytest.raises(IntegrityError):db.commit()
        db.rollback()
