"""R3.2 PostgreSQL integration using invitation-owned fixtures."""
from concurrent.futures import ThreadPoolExecutor
from uuid import UUID
import pytest
from sqlalchemy import select, func, text
from sqlalchemy.orm import Session
from sqlalchemy.exc import IntegrityError
from app.coaching.reviews import TrainerReview
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym, call, link
from tests.test_routines_postgres import assigned, create


def path(g):
    return "/trainers/"+g[1]["t"]["user"]["id"]+"/reviews"


@pytest.mark.parametrize("rating",[0,6,True,1.5,"5"])
def test_strict_rating(gym,rating):
    assert call(gym,"put",path(gym)+"/me",json={"rating":rating}).status_code==422


@pytest.mark.parametrize("data",[
    {"rating":1,"comment":"x"*501},{"rating":1,"author":"forged"},
    {"rating":1,"trainer_id":"forged"},{"rating":1,"athlete_id":"forged"}])
def test_invalid_input(gym,data):
    assert call(gym,"put",path(gym)+"/me",json=data).status_code==422


def complete(assigned):
    g,_=assigned
    r=create(assigned)
    assert call(g,"post","/routines/"+r["id"]+"/complete").status_code==200
    return r


def test_eligibility_history_and_noop(assigned):
    g,rel=assigned;p=path(g)
    assert call(g,"get",p+"/me").json()=={"review":None,"eligible":False}
    assert call(g,"put",p+"/me",json={"rating":5}).status_code==403
    r=create(assigned)
    assert call(g,"get",p+"/me").json()["eligible"] is False
    assert call(g,"post","/routines/"+r["id"]+"/complete").status_code==200
    assert call(g,"get",p+"/me").json()["eligible"] is True
    first=call(g,"put",p+"/me",json={"rating":1,"comment":"  "}).json()
    same=call(g,"put",p+"/me",json={"rating":1,"comment":None}).json()
    assert first==same and first["comment"] is None
    edited=call(g,"put",p+"/me",json={"rating":5,"comment":"x"*500}).json()
    assert edited["id"]==first["id"] and edited["created_at"]==first["created_at"]
    assert edited["updated_at"]>first["updated_at"]
    assert set(edited["author"])=={"id","name","username"}
    profile=call(g,"get","/trainers/"+rel["trainer"]["id"]).json()
    assert profile["rating_average"]==5 and profile["review_count"]==1
    assert profile["capacity_occupied"]==1
    page=call(g,"get",p).json()
    assert page["total"]==1 and page["items"]==[edited]
    assert call(g,"get",p,params={"offset":10}).json()["total"]==1
    assert call(g,"get",p,params={"offset":10}).json()["items"]==[]
    assert call(g,"get","/trainers/me/reviews","t").json()["items"]==[edited]
    assert call(g,"get",p,"t").status_code==403
    assert call(g,"get","/trainers/me/reviews").status_code==403
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    assert call(g,"get",p+"/me").json()=={"review":edited,"eligible":False}
    assert call(g,"put",p+"/me",json={"rating":2}).status_code==403
    link(g)
    assert call(g,"get",p+"/me").json()["eligible"] is True


@pytest.mark.parametrize("params",[{"limit":0},{"limit":51},{"offset":-1}])
def test_pagination_validation(gym,params):
    assert call(gym,"get",path(gym),params=params).status_code==422


def test_empty_permissions(gym):
    assert call(gym,"get",path(gym)).json()=={"items":[],"total":0,"limit":20,"offset":0}
    assert call(gym,"get",path(gym)+"/me","b").json()["eligible"] is False
    assert gym[0].get("/api/v1"+path(gym)).status_code==401


def test_parallel_put_and_sql_constraints(assigned):
    g,_=assigned;complete(assigned);p=path(g)+"/me"
    with ThreadPoolExecutor(2) as pool:
        rows=list(pool.map(lambda n:call(g,"put",p,json={"rating":n}),[2,4]))
    assert all(r.status_code==200 for r in rows)
    assert rows[0].json()["id"]==rows[1].json()["id"]
    with Session(g[2]) as db:
        item=db.scalar(select(TrainerReview).where(TrainerReview.athlete_id==UUID(g[1]["a"]["user"]["id"])))
        assert item.rating in (2,4)
        for rating in [0,6]:
            with pytest.raises(IntegrityError):
                with db.begin_nested():
                    db.execute(text("UPDATE trainer_reviews SET rating=:r WHERE id=:id"),{"r":rating,"id":item.id})
        with pytest.raises(IntegrityError):
            with db.begin_nested():
                db.add(TrainerReview(athlete_id=item.athlete_id,trainer_id=item.trainer_id,rating=3))
                db.flush()
        db.rollback()


@pytest.mark.parametrize("operation",["end","change","deactivate","complete"])
def test_review_races(assigned,operation):
    from app.invitations.service import deactivate_user
    g,rel=assigned
    if operation=="complete":r=create(assigned)
    else:complete(assigned)
    def other():
        if operation=="end":
            return call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code
        if operation=="change":
            return call(g,"post","/coaching/relationships/change",json={
                "trainer_id":g[1]["u"]["user"]["id"],"expected_relationship_id":rel["id"]}).status_code
        if operation=="complete":
            return call(g,"post","/routines/"+r["id"]+"/complete").status_code
        with Session(g[2]) as db:
            deactivate_user(db,UUID(rel["athlete"]["id"]));db.commit()
        return 200
    with ThreadPoolExecutor(2) as pool:
        write=pool.submit(lambda:call(g,"put",path(g)+"/me",json={"rating":4}))
        mutation=pool.submit(other)
        assert mutation.result()==200
        result=write.result()
    assert result.status_code in (200,401,403)
    with Session(g[2]) as db:
        rows=list(db.scalars(select(TrainerReview).where(TrainerReview.athlete_id==UUID(rel["athlete"]["id"]))))
        assert len(rows)==(1 if result.status_code==200 else 0)
    if operation!="complete" and operation!="deactivate":
        assert call(g,"get",path(g)+"/me").json()["eligible"] is False


def test_aggregate_and_pagination_snapshot(gym):
    from sqlalchemy import event
    from app.coaching import service
    from app.coaching.reviews import page
    from app.users.model import utc_now
    g=gym;t=UUID(g[1]["t"]["user"]["id"])
    # SQL fixtures isolate aggregate cardinality from eligibility/API tests.
    with Session(g[2]) as db:
        stamp=utc_now()
        for key,rating in [("a",2),("b",5)]:
            db.add(TrainerReview(athlete_id=UUID(g[1][key]["user"]["id"]),trainer_id=t,
                rating=rating,created_at=stamp,updated_at=stamp))
        db.commit()
    statements=[]
    def record(*args):statements.append(args[2])
    event.listen(g[2],"before_cursor_execute",record)
    try:
        with Session(g[2]) as db:
            values=service.profiles(db,sort="rating")
            assert len(statements)==1
            profile=next(x for x in values if x.id==t)
            assert profile.rating_average==3.5 and profile.review_count==2
            assert profile.capacity_occupied==0 and profile.capacity_available==10
            statements.clear()
            first=page(db,t,1,0);second=page(db,t,1,1)
            assert len(statements)==2
            assert first.total==second.total==2
            assert str(first.items[0].id)<str(second.items[0].id)
    finally:event.remove(g[2],"before_cursor_execute",record)


def test_authorization_and_foreign_experience(assigned):
    import jwt
    from datetime import datetime,timedelta,timezone
    from app.core.config import Settings
    from app.invitations.model import GymInvitation
    from app.invitations.service import deactivate_user
    g,rel=assigned;complete(assigned)
    # Own completion cannot authorize a different athlete or trainer.
    assert call(g,"get",path(g)+"/me","b").json()["eligible"] is False
    assert call(g,"get","/trainers/"+g[1]["u"]["user"]["id"]+"/reviews/me").json()["eligible"] is False
    now=datetime.now(timezone.utc)
    token=jwt.encode({"sub":rel["athlete"]["id"],"iat":now-timedelta(hours=2),
        "exp":now-timedelta(hours=1),"iss":"fittrack-api","aud":"fittrack-clients"},
        Settings().jwt_secret_key.get_secret_value(),algorithm="HS256")
    for method in ["get","put"]:
        kw={"json":{"rating":3}} if method=="put" else {}
        assert getattr(g[0],method)("/api/v1"+path(g)+"/me",headers={"Authorization":"Bearer "+token},**kw).status_code==401
    assert call(g,"put",path(g)+"/me",json={"rating":4}).status_code==200
    with Session(g[2]) as db:
        deactivate_user(db,UUID(rel["trainer"]["id"]));db.commit()
        assert db.scalar(select(func.count()).select_from(TrainerReview).where(TrainerReview.trainer_id==UUID(rel["trainer"]["id"])))==1
    assert call(g,"get",path(g)).status_code==404


def test_review_commit_failure_rolls_back(assigned,monkeypatch):
    from app.coaching import reviews
    from sqlalchemy.exc import SQLAlchemyError
    g,_=assigned;complete(assigned)
    original=reviews.response
    def fail(*args):raise SQLAlchemyError("QA forced failure")
    monkeypatch.setattr(reviews,"response",fail)
    assert call(g,"put",path(g)+"/me",json={"rating":5}).status_code==503
    monkeypatch.setattr(reviews,"response",original)
    assert call(g,"get",path(g)+"/me").json()["review"] is None


def test_revoked_membership_and_cancelled_experience(assigned):
    from app.invitations.model import GymInvitation
    g,rel=assigned;r=create(assigned)
    assert call(g,"post","/coaching/relationships/"+rel["id"]+"/end").status_code==200
    link(g)
    assert call(g,"get",path(g)+"/me").json()["eligible"] is False
    with Session(g[2]) as db:
        item=db.scalar(select(GymInvitation).where(GymInvitation.consumed_by==UUID(rel["athlete"]["id"])))
        item.consumed_by=None;item.consumed_at=None;db.commit()
    assert call(g,"get",path(g)).json()["error"]["code"]=="MEMBERSHIP_REQUIRED"


def test_review_migration_safe_boundary(database):
    from alembic import command
    from alembic.config import Config
    from uuid import uuid4
    _,engine,_=database
    with engine.connect() as c:
        tx=c.begin()
        try:
            schema="reviews_"+uuid4().hex
            c.execute(text('CREATE SCHEMA "'+schema+'"'))
            c.execute(text('SET LOCAL search_path TO "'+schema+'"'))
            cfg=Config("alembic.ini");cfg.attributes["connection"]=c
            command.upgrade(cfg,"head")
            command.downgrade(cfg,"d603direct02")
            command.upgrade(cfg,"head")
            command.check(cfg)
            # The migration refuses a destructive downgrade before any DROP.
            for role in ["ATHLETE","TRAINER"]:
                c.execute(text("INSERT INTO users (id,name,username,email,password_hash,role,is_active,created_at,updated_at) VALUES (:id,:name,:name,:email,'test-only',:role,true,now(),now())"),
                    {"id":uuid4(),"name":role,"email":role+"@example.com","role":role})
            c.execute(text("INSERT INTO trainer_reviews SELECT gen_random_uuid(),a.id,t.id,5,NULL,now(),now() FROM users a,users t WHERE a.role='ATHLETE' AND t.role='TRAINER'"))
            with pytest.raises(RuntimeError,match="Downgrade bloqueado"):
                command.downgrade(cfg,"d603direct02")
            assert c.scalar(text("SELECT count(*) FROM trainer_reviews"))==1
        finally:tx.rollback()
