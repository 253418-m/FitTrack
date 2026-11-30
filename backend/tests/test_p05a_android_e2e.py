"""Opt-in Android UI + real FastAPI/PostgreSQL; fake sensor only in the instrumented APK."""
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
from app.habits.model import DailyHabit, HabitResetGeneration
from app.habits.service import summary


@pytest.fixture
def p05a_api(api):
    try:
        yield api
    finally:
        _, ids, engine = api
        with Session(engine) as db:
            db.execute(delete(DailyHabit).where(DailyHabit.athlete_id.in_(ids)))
            db.execute(delete(HabitResetGeneration).where(HabitResetGeneration.athlete_id.in_(ids)))
            db.commit()


@pytest.mark.skipif(os.getenv("FITTRACK_ANDROID_STEPS_QA") != "1", reason="Exclusive isolated Android steps QA")
def test_real_android_steps(p05a_api):
    client, ids, engine = p05a_api
    with engine.connect() as c:
        assert c.scalar(text("select current_database()")) == "fittrack_test"
        assert c.scalar(text("select version_num from alembic_version")) == "f605habits02"
    adb = str(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe")
    serial = os.getenv("FITTRACK_QA_EMULATOR", "emulator-5554")
    assert serial.startswith("emulator-")
    def device(*args):
        return subprocess.run([adb, "-s", serial, *args], capture_output=True, timeout=30)
    assert device("get-state").stdout.strip() == b"device"
    sdk = int(device("shell", "getprop", "ro.build.version.sdk").stdout)
    for minimum, permission in ((29, "ACTIVITY_RECOGNITION"), (33, "POST_NOTIFICATIONS"), (37, "ACCESS_LOCAL_NETWORK")):
        if sdk >= minimum:
            assert device("shell", "pm", "grant", "com.upchiapas.fittrack", "android.permission." + permission).returncode == 0
    password = secrets.token_urlsafe(24)
    suffix = uuid4().hex[:10]
    data = payload("qa_"+suffix, suffix+"@example.com", "ATHLETE", "P05A QA Athlete")
    data.update(password=password, password_confirmation=password)
    member = register(client, ids, data)["user"]
    aid = UUID(member["id"])
    paths = ["/data/local/tmp/fittrack-p05a.json"]
    stages = ("7999", "8000", "8120", "reset", "logout")
    for stage in stages:
        paths.extend(["/data/local/tmp/p05a-"+stage, "/data/local/tmp/p05a-"+stage+"-ack"])
    server = worker = runner = sock = None
    step_requests = []
    async def observed_app(scope, receive, send):
        if scope.get("method") == "PUT" and scope.get("path", "").endswith("/steps"):
            step_requests.append(scope["path"])
        await app(scope, receive, send)
    try:
        device("shell", "rm", "-f", *paths)
        sock = socket.socket()
        sock.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        sock.bind(("127.0.0.1", 8000))
        server = uvicorn.Server(uvicorn.Config(observed_app, log_level="critical", access_log=False, timeout_keep_alive=5))
        worker = threading.Thread(target=server.run, kwargs={"sockets": [sock]}, daemon=True)
        worker.start()
        for _ in range(200):
            if server.started:
                break
            time.sleep(.05)
        assert server.started
        with tempfile.TemporaryDirectory() as folder:
            private = Path(folder)/"qa.json"
            private.write_text(json.dumps(dict(athlete=member, password=password)), encoding="utf-8")
            assert device("push", str(private), paths[0]).returncode == 0
            runner = subprocess.Popen([adb, "-s", serial, "shell", "am", "instrument", "-w",
                "-e", "p05a", "true", "-e", "class", "com.upchiapas.fittrack.StepWorkflowE2ETest",
                "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner"],
                stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            completed = set()
            deadline = time.monotonic()+240
            while runner.poll() is None and time.monotonic() < deadline:
                for stage in stages:
                    if stage in completed:
                        continue
                    marker = "/data/local/tmp/p05a-"+stage
                    if device("shell", "test", "-f", marker).returncode != 0:
                        continue
                    with Session(engine) as db:
                        row = db.scalar(select(DailyHabit).where(DailyHabit.athlete_id == aid))
                        report = summary(db, aid)
                        if stage in ("7999", "8000", "8120"):
                            reached = int(stage) >= 8000
                            assert row is not None and row.steps == int(stage)
                            assert row.water_completed and row.sleep_completed and not row.stretching_completed
                            assert report.today.steps_completed == reached
                            assert report.completed_count == (3 if reached else 2)
                            assert report.progress_percent == (75 if reached else 50)
                            assert report.goal_reached == reached
                            assert report.current_streak == report.best_streak == (1 if reached else 0)
                            assert len(step_requests) == ("7999", "8000", "8120").index(stage) + 1
                        else:
                            assert row is None
                            generation = db.scalar(select(HabitResetGeneration).where(HabitResetGeneration.athlete_id == aid))
                            assert generation is not None and generation.generation == 1
                            assert report.completed_count == report.current_streak == report.best_streak == 0
                            assert len(step_requests) == 3
                    completed.add(stage)
                    assert device("shell", "touch", marker+"-ack").returncode == 0
                    print("Real PostgreSQL + E24 checkpoint:", stage, "PASS", flush=True)
                time.sleep(.1)
            if runner.poll() is None:
                runner.kill()
                device("shell", "am", "force-stop", "com.upchiapas.fittrack.test")
                pytest.fail("Android runner timed out", pytrace=False)
            output = runner.communicate()[0].decode(errors="replace")
            for line in output.splitlines():
                if "Emulator TYPE_STEP_COUNTER available:" in line:
                    print(line)
            if "OK (1 test)" not in output:
                for line in output.splitlines():
                    if line.startswith(("Error in", "java.lang.", "Reason:", "INSTRUMENTATION_RESULT")):
                        print(line.replace(password, "[REDACTED]"))
                pytest.fail("Steps UI workflow failed; sanitized diagnostics only", pytrace=False)
            assert len(completed) == len(stages)
            print("AndroidJUnitRunner OK (1 test); authenticated UI, test sensor, real E34/PostgreSQL PASS")
    finally:
        if runner is not None and runner.poll() is None:
            runner.kill()
        device("shell", "rm", "-f", *paths)
        if server is not None:
            server.should_exit = True
        if worker is not None:
            worker.join(timeout=15)
            assert not worker.is_alive(), "QA server still active"
        if sock is not None:
            sock.close()
