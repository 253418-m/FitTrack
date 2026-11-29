"""Opt-in real UI QA; caller reserves port 8000 and restores development in finally."""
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

@pytest.mark.skipif(os.getenv("FITTRACK_ANDROID_HABITS_QA") != "1", reason="Exclusive isolated Android habits QA")
def test_real_android_habits(api):
    client, ids, engine = api
    with engine.connect() as c:
        assert c.scalar(text("select current_database()")) == "fittrack_test"
        assert c.scalar(text("select version_num from alembic_version")) == "f605habits02"
    adb = str(Path(os.environ["LOCALAPPDATA"]) / "Android/Sdk/platform-tools/adb.exe")
    serial = os.getenv("FITTRACK_QA_EMULATOR", "emulator-5554")
    assert serial.startswith("emulator-")
    def device(*args):
        return subprocess.run([adb, "-s", serial, *args], capture_output=True, timeout=20)
    assert device("get-state").stdout.strip() == b"device"
    password = secrets.token_urlsafe(24)
    suffix = uuid4().hex[:10]
    data = payload("qa_"+suffix, suffix+"@example.com", "ATHLETE", "P03B QA Athlete")
    data.update(password=password, password_confirmation=password)
    member = register(client, ids, data)["user"]
    aid = UUID(member["id"])
    sock = socket.socket()
    server = None
    worker = None
    runner = None
    private_paths = ["/data/local/tmp/fittrack-p03b.json", "/data/local/tmp/fittrack-p03b-goal", "/data/local/tmp/fittrack-p03b-goal-ack"]
    try:
        sock.bind(("127.0.0.1", 8000))
        server = uvicorn.Server(uvicorn.Config(app, log_level="critical", access_log=False))
        worker = threading.Thread(target=server.run, kwargs={"sockets":[sock]}, daemon=True)
        worker.start()
        for _ in range(100):
            if server.started: break
            time.sleep(.05)
        assert server.started
        device("shell", "rm", "-f", *private_paths)
        with tempfile.TemporaryDirectory() as folder:
            credentials = Path(folder)/"qa.json"
            credentials.write_text(json.dumps(dict(athlete=member, password=password)), encoding="utf-8")
            assert device("push", str(credentials), private_paths[0]).returncode == 0
            runner = subprocess.Popen([adb, "-s", serial, "shell", "am", "instrument", "-w", "-e", "p03b", "true",
                "-e", "class", "com.upchiapas.fittrack.HabitWorkflowE2ETest",
                "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner"], stdout=subprocess.PIPE, stderr=subprocess.PIPE)
            verified_goal = False
            deadline = time.monotonic()+180
            while runner.poll() is None and time.monotonic()<deadline:
                if not verified_goal and device("shell", "test", "-f", private_paths[1]).returncode == 0:
                    with Session(engine) as db:
                        row = db.scalar(select(DailyHabit).where(DailyHabit.athlete_id==aid))
                        assert row is not None and row.water_completed and row.sleep_completed and row.stretching_completed and row.steps==0
                        report = summary(db,aid)
                        assert report.completed_count==3 and report.progress_percent==75 and report.goal_reached
                        assert report.current_streak==1 and report.best_streak==1
                    verified_goal = True
                    assert device("shell", "touch", private_paths[2]).returncode==0
                    print("Real PostgreSQL checkpoint: 3/4, 75%, current/best streak 1 PASS")
                time.sleep(.1)
            if runner.poll() is None:
                runner.kill()
                device("shell","am","force-stop","com.upchiapas.fittrack.test")
                pytest.fail("Android runner timed out",pytrace=False)
            output = runner.communicate()[0].decode(errors="replace")
            if "OK (1 test)" not in output:
                for line in output.splitlines():
                    if line.startswith(("Error in","java.lang.","Reason:","INSTRUMENTATION_RESULT")):
                        print(line.replace(password,"[REDACTED]"))
                pytest.fail("Android UI workflow failed; sanitized diagnostics only",pytrace=False)
            assert verified_goal
        with Session(engine) as db:
            assert db.scalar(select(DailyHabit).where(DailyHabit.athlete_id==aid)) is None
            generation = db.scalar(select(HabitResetGeneration).where(HabitResetGeneration.athlete_id==aid))
            assert generation is not None and generation.generation==1
            report = summary(db,aid)
            assert not report.today.exists and report.today.reset_generation==1
            assert report.completed_count==0 and report.current_streak==0 and report.best_streak==0
        print("AndroidJUnitRunner OK (1 test); UI save/read/reset/logout and PostgreSQL persistence PASS")
    finally:
        if runner is not None and runner.poll() is None: runner.kill()
        device("shell","rm","-f",*private_paths)
        if server is not None: server.should_exit=True
        if worker is not None: worker.join(timeout=10)
        sock.close()
        with Session(engine) as db:
            db.execute(delete(DailyHabit).where(DailyHabit.athlete_id.in_(ids)))
            db.execute(delete(HabitResetGeneration).where(HabitResetGeneration.athlete_id.in_(ids)))
            db.commit()
