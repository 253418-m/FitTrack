"""Opt-in emulator circuit against the real API, isolated PostgreSQL and loopback SMTP."""
from email import policy
from email.parser import BytesParser
from hmac import compare_digest
import os
from secrets import token_hex
import socket
import subprocess
from threading import Thread
from time import monotonic, sleep
from types import SimpleNamespace

import pytest
from sqlalchemy import func, select
from sqlalchemy.orm import Session
from starlette.applications import Starlette
from starlette.responses import PlainTextResponse
from starlette.routing import Mount, Route
import uvicorn

from app.admin.mail import SMTPTransport, get_activation_transport
from app.core.config import get_settings
from app.main import app
from app.users.model import User
from tests.test_p09b_postgres import sandbox
from tests.test_p09c_postgres import SECRET, admin, qa
from tests.test_p09d_postgres import mail_settings, message_link, smtp_server, web


@pytest.fixture
def android_adb():
    adb = os.environ.get("FITTRACK_P09G_ADB")
    if not adb:
        pytest.skip("Opt-in: install debug and Android test APKs with the documented ADB reverse setup")
    return adb


def test_android_registration_cutover(android_adb, web, monkeypatch):
    _, engine, _, settings = web
    admin(web)
    origin = "http://127.0.0.1:8000"
    key = token_hex(32)
    with smtp_server() as mailbox, socket.socket() as listener:
        listener.bind(("127.0.0.1", 8000))
        config = mail_settings(settings, mailbox, origin)
        monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: config)
        monkeypatch.setitem(app.dependency_overrides, get_activation_transport, lambda: SMTPTransport(config))

        def intercepted(request):
            if not compare_digest(request.headers.get("X-P09G-Mailbox", ""), key):
                return PlainTextResponse(status_code=404)
            recipient = request.query_params.get("recipient")
            for raw in reversed(mailbox.messages):
                message = BytesParser(policy=policy.default).parsebytes(raw)
                if str(message["To"]) == recipient:
                    return PlainTextResponse(message_link(SimpleNamespace(messages=[raw])),
                                             headers={"Cache-Control": "no-store"})
            return PlainTextResponse(status_code=404)

        harness = Starlette(routes=[Route("/__p09g_mail", intercepted), Mount("/", app)])
        server = uvicorn.Server(uvicorn.Config(harness, log_level="warning", access_log=False))
        worker = Thread(target=server.run, kwargs={"sockets": [listener]}, daemon=True)
        worker.start()
        try:
            deadline = monotonic() + 8
            while not server.started and worker.is_alive() and monotonic() < deadline:
                sleep(.03)
            assert server.started
            result = subprocess.run([
                android_adb, "-s", os.environ.get("FITTRACK_P09G_SERIAL", "emulator-5554"),
                "shell", "am", "instrument", "-w", "-r", "-e", "class",
                "com.upchiapas.fittrack.RegistrationCutoverInstrumentedTest",
                "-e", "p09g", "true", "-e", "mailboxKey", key, "-e", "adminEmail", "admin@example.com",
                "-e", "adminPassword", SECRET, "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner",
            ], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=210)
            # Never print command-line credentials, mail bodies, received links or tokens.
            output = result.stdout.replace(SECRET, "[redacted]").replace(key, "[redacted]")
            assert result.returncode == 0 and "OK (1 test)" in output, output
            assert len(mailbox.messages) == 2
            with Session(engine) as db:
                counts = dict(db.execute(select(User.role, func.count()).where(
                    User.account_status == "ACTIVE", User.role.in_(("ATHLETE", "TRAINER")),
                ).group_by(User.role)).all())
            assert counts == {"ATHLETE": 1, "TRAINER": 1}
        finally:
            server.should_exit = True
            worker.join(8)
            assert not worker.is_alive()


def test_android_admin_management_views(android_adb, qa, monkeypatch):
    """Exercise ADMIN screens through TCP without sending any mail outside QA."""
    _, engine, _, settings = qa
    config = settings.model_copy(update={"activation_resend_seconds": 1})
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: config)
    admin(qa)
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 8000))
        server = uvicorn.Server(uvicorn.Config(app, log_level="warning", access_log=False))
        worker = Thread(target=server.run, kwargs={"sockets": [listener]}, daemon=True)
        worker.start()
        try:
            deadline = monotonic() + 8
            while not server.started and worker.is_alive() and monotonic() < deadline:
                sleep(.03)
            assert server.started
            result = subprocess.run([
                android_adb, "-s", os.environ.get("FITTRACK_P09G_SERIAL", "emulator-5554"),
                "shell", "am", "instrument", "-w", "-r", "-e", "class",
                "com.upchiapas.fittrack.AdminRealApiInstrumentedTest",
                "-e", "p09f", "true", "-e", "adminEmail", "admin@example.com",
                "-e", "adminPassword", SECRET, "com.upchiapas.fittrack.test/androidx.test.runner.AndroidJUnitRunner",
            ], capture_output=True, text=True, encoding="utf-8", errors="replace", timeout=210)
            output = result.stdout.replace(SECRET, "[redacted]")
            assert result.returncode == 0 and "OK (1 test)" in output, output
            from app.push.model import Device

            with Session(engine) as db:
                assert db.scalar(select(func.count()).select_from(Device)) == 0
                assert db.scalar(select(func.count()).select_from(User).where(
                    User.account_status == "PENDING_ACTIVATION",
                )) == 2
        finally:
            server.should_exit = True
            worker.join(8)
            assert not worker.is_alive()
