"""Opt-in real Android UI + TCP + PostgreSQL. Run serially, port 8000 reserved for QA.

The caller stops only the identified development server and restores it in finally.
No credentials are printed or retained. Existing fixtures own cleanup by UUID.
"""
import json
import os
import secrets
import socket
import subprocess
import tempfile
import threading
import time
from pathlib import Path
from uuid import UUID, uuid4
import pytest
import uvicorn
from sqlalchemy import select, delete, text
from sqlalchemy.orm import Session
from tests.test_auth_postgres import database, api, payload, register
from app.main import app
from app.coaching.model import TrainerAthlete, TrainerRequest
from app.coaching.reviews import TrainerReview
from app.routines.model import Routine, Exercise, RoutineCompletion
from app.habits.model import DailyHabit
from app.routines.service import gym_today

@pytest.mark.skipif(os.getenv("FITTRACK_ANDROID_QA") != "1", reason="Opt-in Android QA, exclusive port 8000")
def test_authenticated_android_workflow(api):
    client, ids, engine = api
    with engine.connect() as connection:
        assert connection.scalar(text("select current_database()")) == "fittrack_test"
        assert connection.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"
    adb = str(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe")
    password = secrets.token_urlsafe(24)
    members = {}
    for role, key in [("ATHLETE", "athlete"), ("TRAINER", "trainer"), ("ATHLETE", "other"), ("TRAINER", "destination")]:
        suffix = uuid4().hex[:10]
        data = payload("qa_"+suffix, suffix+"@example.com", role, "P02D QA "+key)
        data.update(password=password, password_confirmation=password)
        members[key] = register(client, ids, data)["user"]
    login = client.post("/api/v1/auth/login", json={"email": members["athlete"]["email"], "password": password})
    assert login.status_code == 200
    auth = {"Authorization": "Bearer " + login.json()["access_token"]}
    habit_path = f"/api/v1/habits/daily/{gym_today()}"
    saved = client.put(habit_path, headers=auth, json=dict(
        expected_reset_generation=0, expected_id=None, expected_revision=None,
        water_completed=True, sleep_completed=True, stretching_completed=True,
    ))
    assert saved.status_code == 201
    habit = saved.json()
    steps = client.put(habit_path + "/steps", headers=auth, json=dict(
        expected_reset_generation=0, expected_id=habit["id"], expected_revision=habit["revision"], steps=8000,
    ))
    assert steps.status_code == 200 and steps.json()["completed_count"] == 4

    sock = socket.socket()
    server = None
    worker = None
    completion_receipts = []

    async def observe_completion(scope, receive, send):
        async def capture(message):
            if message["type"] == "http.response.start" and message["status"] == 200:
                values = dict(message.get("headers", []))
                completion_receipts.append(values.get(b"x-routine-completion-created"))
            await send(message)

        if scope["type"] == "http" and scope["method"] in {"POST", "PUT"} and scope["path"].endswith("/complete"):
            await app(scope, receive, capture)
        else:
            await app(scope, receive, send)

    def device(*args):
        return subprocess.run([adb,"-s","emulator-5554",*args],capture_output=True,timeout=240)
    try:
        sock.bind(("127.0.0.1",8000))
        server=uvicorn.Server(uvicorn.Config(observe_completion,log_level="critical",access_log=False))
        worker=threading.Thread(target=server.run,kwargs={"sockets":[sock]},daemon=True)
        worker.start()
        for _ in range(100):
            if server.started: break
            time.sleep(.05)
        assert server.started
        with tempfile.TemporaryDirectory() as directory:
            private=Path(directory)/"qa.json"
            private.write_text(json.dumps(dict(members,password=password)),encoding="utf-8")
            assert device("push",str(private),"/data/local/tmp/fittrack-p02d.json").returncode==0
            result=device("shell","am","instrument","-w","-e","p02d","true","-e","class",
                "com.upchiapas.fittrack.WorkflowE2ETest",
                "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner")
            output=result.stdout.decode(errors="replace")
            # Do not expose runner dumps: input semantics may include temporary credentials.
            if "OK (1 test)" not in output:
                for line in output.splitlines():
                    if line.startswith(("Error in", "java.lang.", "Reason:", "INSTRUMENTATION_RESULT")):
                        print(line.replace(password, "[REDACTED]"))
                pytest.fail("Android UI workflow failed; see sanitized diagnostics", pytrace=False)
        assert completion_receipts == [b"false", b"true"]
        with Session(engine) as db:
            rows=list(db.scalars(select(Routine).where(Routine.athlete_id==UUID(members["athlete"]["id"]))))
            assert len(rows)==1 and rows[0].name=="QA Rutina de integracion"
            assert len(list(db.scalars(select(RoutineCompletion).where(RoutineCompletion.routine_id==rows[0].id))))==1
            reviews=list(db.scalars(select(TrainerReview).where(TrainerReview.athlete_id==UUID(members["athlete"]["id"]))))
            assert len(reviews)==1 and reviews[0].rating==4
            assert rows[0].level=="Intermedio" and rows[0].duration_min==45
            assert len(list(db.scalars(select(Exercise).where(Exercise.routine_id==rows[0].id))))==2
        print("Android UI 18-step workflow and PostgreSQL persistence: PASS")
        from urllib.request import Request, urlopen
        from urllib.error import HTTPError
        from datetime import timedelta
        from app.coaching.service import set_capacity
        tokens={}
        def http(method,path,key=None,data=None,invalid=False):
            headers={"Content-Type":"application/json"}
            if key: headers["Authorization"]="Bearer "+tokens[key]
            if invalid: headers["Authorization"]="Bearer invalid-qa-token"
            request=Request("http://127.0.0.1:8000/api/v1"+path,
                data=json.dumps(data).encode() if data is not None else None,
                headers=headers,method=method)
            try: response=urlopen(request,timeout=10)
            except HTTPError as error: response=error
            with response:
                raw=response.read()
                return response.status,json.loads(raw) if raw else None
        for key,member in members.items():
            status,session=http("POST","/auth/login",data=dict(email=member["email"],password=password))
            assert status==200
            tokens[key]=session["access_token"]
            assert http("GET","/users/me",key)[1]["id"]==member["id"]
        assert http("GET","/routines")[0]==401
        assert http("GET","/routines",invalid=True)[0]==401
        for query in [members["trainer"]["name"],members["trainer"]["username"],"@"+members["trainer"]["username"]]:
            from urllib.parse import urlencode
            assert members["trainer"]["id"] in [r["id"] for r in http("GET","/trainers?"+urlencode(dict(query=query)),"athlete")[1]]
        cap=http("GET","/coaching/capacity","trainer")[1]
        assert cap==dict(capacity_total=10,capacity_occupied=1,capacity_available=9)
        relationship=http("GET","/coaching/me","athlete")[1]["relationship"]
        assert http("GET","/coaching/athletes","trainer")[1][0]["athlete"]["id"]==members["athlete"]["id"]
        assert http("GET","/coaching/athletes/"+members["athlete"]["id"],"trainer")[0]==200
        item=http("GET","/routines","athlete")[1][0]; rid=item["id"]
        assert item["status"]=="COMPLETED" and item["completed_at"]
        assert http("POST","/routines/"+rid+"/complete","athlete")==(200,item)
        assert completion_receipts == [b"false", b"true", b"false"]
        assert http("GET","/routines/"+rid,"other")[0] in (403,404)
        assert http("POST","/routines/"+rid+"/complete","trainer")[0]==403
        assert http("DELETE","/routines/"+rid+"?expected_revision="+str(item["revision"]),"trainer")[0]==409
        update={k:item[k] for k in ("scheduled_date","name","muscle_group","level","duration_minutes")}
        update.update(expected_revision=item["revision"],exercises=[dict(name="Sentadillas",sets=3,repetitions=12,position=0)])
        assert http("PUT","/routines/"+rid,"trainer",update)[0]==409
        create=dict(update,athlete_id=members["athlete"]["id"]);create.pop("expected_revision")
        assert http("POST","/routines","trainer",create)[0]==409
        assert http("POST","/routines","athlete",create)[0]==403
        assert http("PUT","/routines/"+rid,"athlete",update)[0]==403
        assert http("DELETE","/routines/"+rid+"?expected_revision=1","athlete")[0]==403
        create["scheduled_date"]=str(gym_today()+timedelta(days=1))
        status,future=http("POST","/routines","trainer",create);assert status==201
        assert http("POST","/routines/"+future["id"]+"/complete","athlete")[0]==409
        review_path="/trainers/"+members["trainer"]["id"]+"/reviews"
        original=http("GET",review_path+"/me","athlete")[1]
        assert original["eligible"] and original["review"]["rating"]==4
        status,edited=http("PUT",review_path+"/me","athlete",dict(rating=5,comment="Opinion QA editada"));assert status==200
        assert edited["id"]==original["review"]["id"]
        profile=http("GET","/trainers/"+members["trainer"]["id"],"athlete")[1]
        assert profile["rating_average"]==5 and profile["review_count"]==1
        page=http("GET","/trainers/me/reviews","trainer")[1]
        assert page["total"]==1 and set(page["items"][0]["author"])=={"id","name","username"}
        with Session(engine) as db:
            set_capacity(db,UUID(members["destination"]["id"]),0);db.commit()
        change=dict(trainer_id=members["destination"]["id"],expected_relationship_id=relationship["id"])
        assert http("POST","/coaching/relationships/change","athlete",change)[0]==409
        assert http("GET","/coaching/me","athlete")[1]["relationship"]["id"]==relationship["id"]
        with Session(engine) as db:
            set_capacity(db,UUID(members["destination"]["id"]),10);db.commit()
        assert http("POST","/coaching/relationships/change","athlete",change)[0]==200
        assert http("GET","/routines/"+rid,"athlete")[0] in (403,404)
        assert http("GET","/routines/"+rid,"destination")[0] in (403,404)
        assert http("GET","/routines/"+rid,"trainer")[1]["status"]=="COMPLETED"
        assert http("GET","/routines/"+future["id"],"trainer")[1]["status"]=="CANCELLED"
        assert http("GET",review_path,"athlete")[1]["total"]==1
        assert not http("GET",review_path+"/me","athlete")[1]["eligible"]
        active=http("GET","/coaching/me","athlete")[1]["relationship"]
        assert http("POST","/coaching/relationships/"+active["id"]+"/end","destination")[0]==403
        print("Authenticated TCP secondary flows: PASS")
    finally:
        device("shell","rm","-f","/data/local/tmp/fittrack-p02d.json")
        if server is not None: server.should_exit=True
        if worker is not None: worker.join(timeout=10)
        sock.close()
        with Session(engine) as db:
            owned=list(db.scalars(select(Routine.id).where(Routine.athlete_id.in_(ids))))
            db.execute(delete(DailyHabit).where(DailyHabit.athlete_id.in_(ids)))
            db.execute(delete(RoutineCompletion).where(RoutineCompletion.routine_id.in_(owned)))
            db.execute(delete(Exercise).where(Exercise.routine_id.in_(owned)))
            db.execute(delete(Routine).where(Routine.id.in_(owned)))
            db.execute(delete(TrainerReview).where(TrainerReview.athlete_id.in_(ids)))
            db.execute(delete(TrainerAthlete).where(TrainerAthlete.athlete_id.in_(ids)))
            db.execute(delete(TrainerRequest).where(TrainerRequest.athlete_id.in_(ids)))
            db.commit()
