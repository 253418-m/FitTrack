"""Opt-in isolated emulator QA. Caller restores development in finally."""
import json
import os
import secrets
import socket
import subprocess
import tempfile
import threading
import time
from pathlib import Path
from uuid import uuid4
import pytest
import uvicorn
from sqlalchemy import select, delete, text
from sqlalchemy.orm import Session
from tests.test_auth_postgres import database, api, payload, register
from app.main import app
from app.coaching.model import TrainerAthlete
from app.routines.model import Routine, Exercise, RoutineCompletion
from app.routines.service import gym_today

@pytest.fixture
def p04a_api(api):
    # Covers setup failures too, before the TCP server is started.
    try:
        yield api
    finally:
        _, ids, engine = api
        with Session(engine) as db:
            owned = list(db.scalars(select(Routine.id).where(Routine.athlete_id.in_(ids))))
            db.execute(delete(RoutineCompletion).where(RoutineCompletion.routine_id.in_(owned)))
            db.execute(delete(Exercise).where(Exercise.routine_id.in_(owned)))
            db.execute(delete(Routine).where(Routine.id.in_(owned)))
            db.execute(delete(TrainerAthlete).where(TrainerAthlete.athlete_id.in_(ids)))
            db.commit()

@pytest.mark.skipif(os.getenv("FITTRACK_ANDROID_OFFLINE_QA") != "1", reason="Exclusive isolated Android Room QA")
def test_android_offline_workflow(p04a_api):
    client, ids, engine = p04a_api
    with engine.connect() as c:
        assert c.scalar(text("select current_database()")) == "fittrack_test"
        assert c.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"
    adb = str(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe")
    def device(*args):
        return subprocess.run([adb, "-s", "emulator-5554", *args], capture_output=True, timeout=30)
    assert device("get-state").stdout.strip() == b"device"
    password = secrets.token_urlsafe(24)
    members, headers = {}, {}
    for key, role in [("athlete", "ATHLETE"), ("trainer", "TRAINER"), ("other", "ATHLETE")]:
        suffix = uuid4().hex[:10]
        data = payload("qa_"+suffix, suffix+"@example.com", role, "P04A QA "+key)
        data.update(password=password, password_confirmation=password)
        members[key] = register(client, ids, data)["user"]
        response = client.post("/api/v1/auth/login", json=dict(email=members[key]["email"], password=password))
        assert response.status_code == 200
        headers[key] = {"Authorization": "Bearer "+response.json()["access_token"]}
    relationship = client.post("/api/v1/coaching/relationships", headers=headers["athlete"],
        json=dict(trainer_id=members["trainer"]["id"]))
    assert relationship.status_code == 201
    relationship_id = relationship.json()["id"]
    response = client.post("/api/v1/routines", headers=headers["trainer"], json=dict(
        athlete_id=members["athlete"]["id"], scheduled_date=str(gym_today()),
        name="QA Rutina offline", muscle_group="Pierna", level="Intermedio", duration_minutes=45,
        exercises=[dict(name="Sentadillas", sets=3, repetitions=12, position=0),
                   dict(name="Zancadas", sets=3, repetitions=10, position=1)]))
    assert response.status_code == 201
    server = worker = sock = runner = None
    paths = ["/data/local/tmp/fittrack-p04a.json"]
    for name in ["downloaded", "reconnect", "revoke", "other-offline"]:
        paths.extend(["/data/local/tmp/p04a-"+name, "/data/local/tmp/p04a-"+name+"-ack"])
    async def qa_app(scope, receive, send):
        async def observed_send(message):
            if scope.get("path") == "/api/v1/auth/login" and message["type"] == "http.response.start":
                print("QA UI login response HTTP", message["status"], flush=True)
            await send(message)
        await app(scope, receive, observed_send)
    def start():
        nonlocal server, worker, sock
        sock = socket.socket()
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        sock.bind(("127.0.0.1", 8000))
        server = uvicorn.Server(uvicorn.Config(qa_app, log_level="critical", access_log=False, timeout_keep_alive=5))
        worker = threading.Thread(target=server.run, kwargs={"sockets": [sock]}, daemon=True)
        worker.start()
        for _ in range(200):
            if server.started: return
            time.sleep(.05)
        raise AssertionError("QA server failed to start")
    def stop():
        nonlocal server, worker, sock
        if server is not None: server.should_exit = True
        if worker is not None:
            worker.join(timeout=15)
            assert not worker.is_alive(), "QA server did not stop"
        if sock is not None: sock.close()
        server = worker = sock = None
    try:
        device("shell", "rm", "-f", *paths)
        start()
        with tempfile.TemporaryDirectory() as folder:
            private = Path(folder)/"qa.json"
            private.write_text(json.dumps(dict(athlete=members["athlete"], other=members["other"], password=password)), encoding="utf-8")
            assert device("push", str(private), paths[0]).returncode == 0
            runner = subprocess.Popen([adb, "-s", "emulator-5554", "shell", "am", "instrument", "-w",
                "-e", "p04a", "true", "-e", "class", "com.upchiapas.fittrack.OfflineWorkflowE2ETest",
                "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner"],
                stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            done = set()
            deadline = time.monotonic()+240
            while runner.poll() is None and time.monotonic() < deadline:
                for stage in ["downloaded", "reconnect", "revoke", "other-offline"]:
                    if stage in done: continue
                    marker = "/data/local/tmp/p04a-"+stage
                    if device("shell", "test", "-f", marker).returncode != 0: continue
                    if stage in ["downloaded", "other-offline"]: stop()
                    elif stage == "reconnect": start()
                    else:
                        ended = client.post("/api/v1/coaching/relationships/"+relationship_id+"/end",
                            headers=headers["athlete"])
                        assert ended.status_code == 200
                    done.add(stage)
                    assert device("shell", "touch", marker+"-ack").returncode == 0
                    print("QA checkpoint:", stage, "PASS")
                time.sleep(.15)
            if runner.poll() is None:
                runner.kill()
                device("shell", "am", "force-stop", "com.upchiapas.fittrack.test")
                pytest.fail("Android runner timed out", pytrace=False)
            output = runner.communicate()[0].decode(errors="replace")
            if "OK (1 test)" not in output:
                for line in output.splitlines():
                    if line.startswith(("Error in", "java.lang.", "Reason:", "INSTRUMENTATION_RESULT")):
                        print(line.replace(password, "[REDACTED]"))
                pytest.fail("Offline UI workflow failed; sanitized diagnostics only", pytrace=False)
            assert len(done) == 4
        print("AndroidJUnitRunner OK (1 test); real Room, TCP interruption, revocation and isolation PASS")
    finally:
        if runner is not None and runner.poll() is None: runner.kill()
        device("shell", "rm", "-f", *paths)
        stop()
        with Session(engine) as db:
            owned = list(db.scalars(select(Routine.id).where(Routine.athlete_id.in_(ids))))
            db.execute(delete(RoutineCompletion).where(RoutineCompletion.routine_id.in_(owned)))
            db.execute(delete(Exercise).where(Exercise.routine_id.in_(owned)))
            db.execute(delete(Routine).where(Routine.id.in_(owned)))
            db.execute(delete(TrainerAthlete).where(TrainerAthlete.athlete_id.in_(ids)))
            db.commit()
