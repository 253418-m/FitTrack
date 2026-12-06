from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from datetime import timedelta
from email import policy
from email.parser import BytesParser
from hashlib import sha256
import logging
from pathlib import Path
import re
import socket
from socketserver import BaseRequestHandler, ThreadingTCPServer
from threading import Event, Thread
from time import monotonic, sleep
from urllib.parse import parse_qs, urlsplit
from uuid import UUID, uuid4

from fastapi.testclient import TestClient
import httpx
import pytest
from sqlalchemy import select
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session
import uvicorn

from app.activation import router as routes, security, service
from app.admin.mail import MailResult, SMTPTransport, get_activation_transport
from app.admin.model import ActivationEmailAttempt, ActivationToken
from app.core.config import Settings, get_settings
from app.core.security import verify_password
from app.main import app
from app.users.model import User, utc_now
from tests.test_p09b_postgres import sandbox
from tests.test_p09c_postgres import ADMIN, ROOT, REASON, admin, data, headers, login, qa, with_key


ORIGIN = "http://127.0.0.1:8119"
PASSWORD = " contraseña sintética exacta "


class CaptureMail:
    def __init__(self):
        self.last_token = None

    def deliver(self, email, token):
        self.last_token = token
        return MailResult("ACCEPTED")


@pytest.fixture
def web(qa, monkeypatch):
    client, engine, _, settings = qa
    settings = settings.model_copy(update={
        "activation_public_origin": ORIGIN,
        "activation_allow_http_loopback": True,
        "activation_resend_seconds": 1,
    })
    mail = CaptureMail()
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: settings)
    monkeypatch.setitem(app.dependency_overrides, get_activation_transport, lambda: mail)
    monkeypatch.setattr(security, "limits", security.ActivationLimits())
    return client, engine, mail, settings


def pending(web, role="ATHLETE"):
    client, _, mail, _ = web
    _, auth = admin(web)
    person = data(role)
    response = client.post(ADMIN + "/users", headers=with_key(auth), json=person)
    assert response.status_code == 201
    return response.json(), person, auth, mail.last_token


def form(token, username="  Prueba_1  ", password=PASSWORD):
    return {
        "token": token, "username": username, "password": password, "password_confirmation": password,
    }


def assert_protected(response):
    for key, value in security.HEADERS.items():
        assert response.headers[key] == value


def test_activation_unavailable_is_html_with_security_headers(web, monkeypatch):
    from app.db.session import get_db

    client, _, _, _ = web

    def unavailable():
        raise RuntimeError("Synthetic isolation failure")

    monkeypatch.setitem(app.dependency_overrides, get_db, unavailable)
    response = client.get("/activate", params={"token": "invalid"})
    assert response.status_code == 503
    assert response.headers["content-type"].startswith("text/html")
    assert "Synthetic isolation failure" not in response.text
    assert_protected(response)


def test_get_is_repeatable_then_form_activates_with_same_uuid(web):
    client, engine, _, _ = web
    created, person, auth, token = pending(web)
    uid = UUID(created["user_id"])
    with Session(engine) as db:
        version = db.get(User, uid).session_version
    for _ in range(2):
        view = client.get("/activate", params={"token": token})
        assert view.status_code == 200
        assert re.search(r'id="registered-email"[^>]*readonly', view.text)
        assert "name=\"email\"" not in view.text
        assert "http://" not in view.text and person["email"] in view.text
        assert_protected(view)
    assert login(client, person["email"], PASSWORD).status_code == 401
    response = client.post("/activate", data=form(token), follow_redirects=False)
    assert response.status_code == 303 and response.headers["location"] == "/activate/success"
    assert_protected(response)
    assert "HttpOnly" in response.headers["set-cookie"] and "Path=/activate/success" in response.headers["set-cookie"]
    success = client.get("/activate/success")
    assert success.status_code == 200 and "Android" in success.text
    assert 'class="result-icon"' in success.text and "#22C55E" in success.text
    assert_protected(success)
    assert "Max-Age=0" in success.headers["set-cookie"]
    direct = client.get("/activate/success")
    assert direct.status_code == 404
    assert 'class="result-icon"' in direct.text and "#F59E0B" in direct.text
    assert "#22C55E" not in direct.text
    result = login(client, person["email"], PASSWORD)
    assert result.status_code == 200
    assert client.get(ROOT + "/users/me", headers=headers(result.json())).json()["id"] == str(uid)
    assert client.get(ROOT + "/trainers", headers=headers(result.json())).status_code == 200
    assert client.get(ROOT + "/users/me", headers=auth).json()["role"] == "ADMIN"
    assert client.post("/activate", data=form(token), follow_redirects=False).status_code == 404
    with Session(engine) as db:
        account = db.get(User, uid)
        assert account.session_version == version and account.folio == created["folio"]
        assert account.username == "prueba_1" and account.password_hash.startswith("$argon2id$")
        assert verify_password(PASSWORD, account.password_hash)
        assert db.scalar(select(ActivationToken.consumed_at)) is not None


@pytest.mark.parametrize("state", ["expired", "revoked", "consumed", "inactive", "no_authorization"])
def test_generic_rejection_without_identity(web, state):
    client, engine, _, _ = web
    created, person, _, token = pending(web)
    with Session(engine) as db, db.begin():
        row = db.scalar(select(ActivationToken))
        if state == "expired":
            row.issued_at -= timedelta(days=2)
            row.expires_at -= timedelta(days=2)
        elif state == "revoked":
            row.revoked_at = utc_now()
        elif state == "consumed":
            row.consumed_at = utc_now()
        elif state == "inactive":
            db.get(User, UUID(created["user_id"])).account_status = "INACTIVE"
        else:
            from app.admin.model import SportAuthorization
            db.delete(db.get(SportAuthorization, UUID(created["user_id"])))
    bad = client.get("/activate", params={"token": token})
    assert bad.status_code == 404 and person["email"] not in bad.text and token not in bad.text
    assert bad.text == client.get("/activate", params={"token": "malformed"}).text
    assert client.post("/activate", data=form(token), follow_redirects=False).status_code == 404
    assert_protected(bad)


def test_validation_escaped_html_and_conflict_keep_link(web):
    client, engine, _, _ = web
    created, _, _, token = pending(web)
    original = User(name="Ocupado", email="unique@example.com", role="ATHLETE", username="occupied",
                    password_hash="synthetic-hash")
    with Session(engine) as db, db.begin():
        db.add(original)
        db.get(User, UUID(created["user_id"])).email = "<script>@example.com"
    view = client.get("/activate", params={"token": token})
    assert "&lt;script&gt;@example.com" in view.text
    for body, status in [
        (form(token, username="occupied"), 409),
        (form(token, username="<script>"), 422),
        (form(token) | {"password_confirmation": "different"}, 422),
        (form(token) | {"email": "other@example.com"}, 422),
    ]:
        response = client.post("/activate", data=body, follow_redirects=False)
        assert response.status_code == status
        assert PASSWORD not in response.text and "other@example.com" not in response.text
        assert_protected(response)
    assert client.get("/activate", params={"token": token}).status_code == 200


def test_rollback_and_capacity_reduction_preserve_reservation(web, monkeypatch):
    client, engine, _, settings = web
    created, _, _, token = pending(web)
    with Session(engine) as db, db.begin():
        db.add(User(name="Otra", email="other@example.com", role="ATHLETE", username="other",
                    password_hash="synthetic-hash"))
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: settings.model_copy(update={"gym_athlete_limit": 1}))
    with monkeypatch.context() as patch:
        patch.setattr(service.Session, "commit", lambda _: (_ for _ in ()).throw(SQLAlchemyError("synthetic")))
        response = client.post("/activate", data=form(token), follow_redirects=False)
        assert response.status_code == 503 and "set-cookie" not in response.headers
    assert client.get("/activate", params={"token": token}).status_code == 200
    assert client.post("/activate", data=form(token), follow_redirects=False).status_code == 303
    with Session(engine) as db:
        assert db.get(User, UUID(created["user_id"])).account_status == "ACTIVE"


def test_two_posts_only_one_consumes(web):
    client, _, _, _ = web
    _, _, _, token = pending(web)
    with ThreadPoolExecutor(2) as pool:
        statuses = list(pool.map(
            lambda i: client.post("/activate", data=form(token, username=f"race_{i}"), follow_redirects=False).status_code,
            range(2),
        ))
    assert sorted(statuses) == [303, 404]


@pytest.mark.parametrize("action", ["deactivate", "activation/resend"])
def test_pending_activation_rechecks_after_admin_mutation(web, monkeypatch, action):
    client, engine, _, _ = web
    created, _, auth, token = pending(web)
    with Session(engine) as db, db.begin():
        db.scalar(select(ActivationToken)).issued_at -= timedelta(minutes=2)
    wait, resume = Event(), Event()
    original_lock = service.lock_role

    def delayed(db, role):
        wait.set()
        assert resume.wait(5)
        original_lock(db, role)

    monkeypatch.setattr(service, "lock_role", delayed)
    with ThreadPoolExecutor(1) as pool:
        future = pool.submit(client.post, "/activate", data=form(token), follow_redirects=False)
        try:
            assert wait.wait(5)
            result = client.post(ADMIN + f"/users/{created['user_id']}/{action}", headers=with_key(auth),
                                 json=REASON if action == "deactivate" else None)
            assert result.status_code == 200
        finally:
            resume.set()
        assert future.result().status_code == 404


def test_success_receipt_is_signed_fixed_and_expires(web, monkeypatch):
    client, _, _, settings = web
    assert client.get("/activate/success").status_code == 404
    good = security.issue_success(settings)
    assert security.valid_success(good, settings)
    assert not security.valid_success(good[:-1] + ("1" if good[-1] == "0" else "0"), settings)
    now = security.time()
    monkeypatch.setattr(security, "time", lambda: now + security.COOKIE_TTL + 1)
    assert client.get("/activate/success", headers={"Cookie": f"{security.COOKIE}={good}"}).status_code == 404


def test_origin_size_rate_and_log_filter(web, caplog):
    from app.auth.registration_limit import RegistrationLimiter

    client, _, _, _ = web
    _, _, _, token = pending(web)
    for args, expected in [
        ({"headers": {"Origin": "https://other.invalid"}, "data": form(token)}, 403),
        ({"headers": {"Sec-Fetch-Site": "cross-site"}, "data": form(token)}, 403),
        ({"json": form(token)}, 422),
        ({"data": form(token, password="x" * 4100)}, 422),
    ]:
        response = client.post("/activate", follow_redirects=False, **args)
        assert response.status_code == expected
        assert token not in response.text and PASSWORD not in response.text
        assert_protected(response)
    security.limits.token = RegistrationLimiter(per_peer=1, total=2)
    body = form(token) | {"password_confirmation": "invalid"}
    assert client.post("/activate", data=body, follow_redirects=False).status_code == 422
    rate = client.post("/activate", data=body, follow_redirects=False)
    assert rate.status_code == 429 and int(rate.headers["retry-after"]) >= 1
    caplog.set_level(logging.INFO, logger="uvicorn.access")
    logging.getLogger("uvicorn.access").info(
        '%s - "%s %s HTTP/%s" %d', "loopback", "GET", "/activate?token=" + token, "1.1", 200,
    )
    assert token not in caplog.text and "GET /activate HTTP/1.1" in caplog.text


class Mailbox(BaseRequestHandler):
    def handle(self):
        def reply(line):
            self.request.sendall(line + b"\r\n")

        reply(b"220 local fixture")
        with self.request.makefile("rb") as stream:
            while line := stream.readline():
                command = line.split(maxsplit=1)[0].upper()
                if command == b"EHLO":
                    reply(b"250 local fixture")
                elif command in (b"MAIL", b"RCPT"):
                    reply(b"250 OK")
                elif command == b"DATA":
                    reply(b"354 End with dot")
                    lines = []
                    while part := stream.readline():
                        if part == b".\r\n":
                            break
                        lines.append(part[1:] if part.startswith(b"..") else part)
                    self.server.messages.append(b"".join(lines))
                    if self.server.outcome == "unknown":
                        return
                    reply(b"550 Synthetic failure" if self.server.outcome == "failed" else b"250 Accepted")
                elif command == b"QUIT":
                    reply(b"221 Bye")
                    return
                else:
                    reply(b"500 Unknown command")


@contextmanager
def smtp_server(outcome="accepted"):
    with ThreadingTCPServer(("127.0.0.1", 0), Mailbox) as server:
        server.messages = []
        server.outcome = outcome
        thread = Thread(target=server.serve_forever, daemon=True)
        thread.start()
        try:
            yield server
        finally:
            server.shutdown()
            thread.join(5)


def mail_settings(settings, mailbox, origin=ORIGIN):
    return Settings(**(settings.model_dump() | {
        "activation_public_origin": origin, "activation_allow_http_loopback": True,
        "activation_mail_enabled": True, "activation_mail_from": "sender@example.com",
        "activation_smtp_host": "127.0.0.1", "activation_smtp_port": mailbox.server_address[1],
        "activation_smtp_plaintext_loopback": True,
    }))


def message_link(mailbox):
    message = BytesParser(policy=policy.default).parsebytes(mailbox.messages[-1])
    plain = message.get_body(preferencelist=("plain",)).get_content()
    html = message.get_body(preferencelist=("html",)).get_content()
    link = re.search(r"https?://[^\s]+", plain).group()
    assert "FitTrack Gym" in message["Subject"] and link in html
    assert html.count(f'href="{link}"') == 2
    assert "FitTrack Gym" in re.sub(r"<svg\b.*?</svg>", "", html, flags=re.DOTALL)
    return link


@pytest.mark.parametrize("outcome, expected", [("failed", "FAILED"), ("unknown", "UNKNOWN")])
def test_smtp_negative_outcomes_do_not_revert_creation(web, monkeypatch, outcome, expected):
    client, _, _, settings = web
    _, auth = admin(web)
    with smtp_server(outcome) as mailbox:
        config = mail_settings(settings, mailbox)
        monkeypatch.setitem(app.dependency_overrides, get_activation_transport, lambda: SMTPTransport(config))
        payload, key = data(), uuid4()
        created = client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload)
        assert created.status_code == 201 and created.json()["email_attempt"]["status"] == expected
        assert client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload).json() == created.json()
        assert len(mailbox.messages) == 1


def test_http_admin_smtp_web_login_both_roles(web, monkeypatch, caplog):
    _, engine, _, settings = web
    _, auth = admin(web)
    with smtp_server() as mailbox, socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        origin = f"http://127.0.0.1:{listener.getsockname()[1]}"
        config = mail_settings(settings, mailbox, origin)
        monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: config)
        monkeypatch.setitem(app.dependency_overrides, get_activation_transport, lambda: SMTPTransport(config))
        server = uvicorn.Server(uvicorn.Config(app, log_config=None, log_level="info", access_log=True))
        thread = Thread(target=server.run, kwargs={"sockets": [listener]}, daemon=True)
        caplog.set_level(logging.INFO, logger="uvicorn.access")
        thread.start()
        try:
            deadline = monotonic() + 8
            while not server.started and thread.is_alive() and monotonic() < deadline:
                sleep(.03)
            assert server.started
            with httpx.Client(base_url=origin, timeout=5) as client:
                schema = client.get("/openapi.json").json()["paths"]
                assert set(schema["/activate"]) == {"get", "post"}
                assert "get" in schema["/activate/success"]
                people = {}
                for role in ("ATHLETE", "TRAINER"):
                    person = data(role)
                    response = client.post(ADMIN + "/users", headers=with_key(auth) | {
                        "X-Forwarded-Host": "wrong.invalid",
                    }, json=person)
                    assert response.status_code == 201 and response.json()["email_attempt"]["status"] == "ACCEPTED"
                    created = response.json()
                    assert login(client, person["email"], PASSWORD).status_code == 401
                    link = message_link(mailbox)
                    assert link.startswith(origin + "/activate?") and "wrong.invalid" not in link
                    token = parse_qs(urlsplit(link).query)["token"][0]
                    assert client.get(link).status_code == 200
                    success = client.post("/activate", data=form(token, username=f"test_{role.lower()}"))
                    assert success.status_code == 303 and client.get(success.headers["location"]).status_code == 200
                    signed_in = login(client, person["email"], PASSWORD).json()
                    assert signed_in["user"]["id"] == created["user_id"]
                    assert signed_in["user"]["role"] == role
                    people[role] = (person, signed_in)
                    detail = client.get(ADMIN + "/users/" + created["user_id"], headers=auth).json()
                    assert detail["account_status"] == "ACTIVE" and detail["folio"] == created["folio"]
                    sport_path = "/trainers" if role == "ATHLETE" else "/coaching/capacity"
                    sport = client.get(ROOT + sport_path, headers=headers(signed_in))
                    assert sport.status_code == 200
                    if role == "TRAINER":
                        assert sport.json()["capacity_total"] == 10
                    assert client.get(link).status_code == 404
                    assert token not in caplog.text and PASSWORD not in caplog.text
                assert client.get(ROOT + "/users/me", headers=auth).json()["role"] == "ADMIN"

                athlete, signed_in = people["ATHLETE"]
                athlete_id = signed_in["user"]["id"]
                trainer_id = people["TRAINER"][1]["user"]["id"]
                athlete_auth = headers(signed_in)
                assert client.get(ADMIN + "/summary", headers=athlete_auth).status_code == 403
                assert client.get(ROOT + "/users/me", headers=athlete_auth).status_code == 200
                assert client.post(ROOT + "/coaching/relationships", headers=athlete_auth,
                                   json={"trainer_id": trainer_id}).status_code == 201
                installation = ROOT + f"/devices/{uuid4()}"
                assert client.put(installation, headers=athlete_auth,
                                  json={"platform": "ANDROID", "fcm_token": "synthetic-p09h"}).status_code == 200

                target = ADMIN + "/users/" + athlete_id
                request = with_key(auth)
                excluded = client.post(target + "/deactivate", headers=request, json=REASON)
                assert excluded.status_code == 200 and excluded.json()["account_status"] == "INACTIVE"
                assert client.get(ROOT + "/users/me", headers=athlete_auth).status_code == 401
                assert client.get(ADMIN + "/summary", headers=auth).json()["capacity_by_role"]["ATHLETE"]["occupied"] == 0

                restored = client.post(target + "/reactivate", headers=with_key(auth), json=REASON)
                assert restored.status_code == 200 and restored.json()["account_status"] == "ACTIVE"
                replay = client.post(target + "/deactivate", headers=request, json=REASON)
                assert replay.status_code == 200 and replay.json() == excluded.json()
                assert client.get(ROOT + "/users/me", headers=athlete_auth).status_code == 401
                assert client.get(ADMIN + "/summary", headers=auth).json()["capacity_by_role"]["ATHLETE"]["occupied"] == 1
                fresh = login(client, athlete["email"], PASSWORD)
                assert fresh.status_code == 200
                assert client.get(ROOT + "/users/me", headers=headers(fresh.json())).status_code == 200

                from app.coaching.model import TrainerAthlete
                from app.push.model import Device

                with Session(engine) as db:
                    ended = db.scalar(select(TrainerAthlete).where(TrainerAthlete.athlete_id == UUID(athlete_id)))
                    assert ended is not None and ended.end_reason == "ACCOUNT_DEACTIVATED"
                    assert db.scalar(select(Device).where(Device.user_id == UUID(athlete_id))) is None
        finally:
            server.should_exit = True
            thread.join(8)
            assert not thread.is_alive()


def test_origin_policy_and_external_tls_configuration(web):
    _, _, _, settings = web
    source = settings.model_dump()
    for value in ("http://example.com", "https://good.invalid@bad.invalid", "https://good.invalid/form", "https://good.invalid/?a=1"):
        with pytest.raises(ValueError):
            Settings(**(source | {"activation_public_origin": value}))
    with pytest.raises(ValueError):
        Settings(**(source | {"activation_smtp_host": "smtp.example.com", "activation_smtp_plaintext_loopback": True}))
    secure = Settings(**(source | {"activation_public_origin": "https://example.com/"}))
    assert secure.activation_public_origin == "https://example.com"

def test_concurrent_username_conflict_between_roles(web):
    client, engine, mail, _ = web
    _, auth = admin(web)
    tokens = []
    for role in ("ATHLETE", "TRAINER"):
        assert client.post(ADMIN + "/users", headers=with_key(auth), json=data(role)).status_code == 201
        tokens.append(mail.last_token)
    with ThreadPoolExecutor(2) as pool:
        statuses = list(pool.map(
            lambda token: client.post("/activate", data=form(token), follow_redirects=False).status_code,
            tokens,
        ))
    assert sorted(statuses) == [303, 409]
    retry = tokens[statuses.index(409)]
    with Session(engine) as db:
        assert db.scalar(select(ActivationToken.consumed_at).where(
            ActivationToken.digest == sha256(retry.encode()).hexdigest()
        )) is None
    assert client.get("/activate", params={"token": retry}).status_code == 200


def test_stale_pending_is_reported_unknown_without_replay(web):
    client, engine, _, _ = web
    created, _, auth, _ = pending(web)
    with Session(engine) as db, db.begin():
        attempt = db.scalar(select(ActivationEmailAttempt))
        attempt.status = "PENDING"
        attempt.created_at -= timedelta(minutes=6)
    detail = client.get(ADMIN + "/users/" + created["user_id"], headers=auth)
    assert detail.json()["last_email_attempt"]["status"] == "UNKNOWN"
    with Session(engine) as db:
        assert db.scalar(select(ActivationEmailAttempt.status)) == "PENDING"


def test_smtp_tls_rejects_untrusted_certificate_and_accepts_test_ca(web, tmp_path, monkeypatch):
    from datetime import datetime, timezone
    from ipaddress import ip_address
    import ssl

    from cryptography import x509
    from cryptography.hazmat.primitives import hashes, serialization
    from cryptography.hazmat.primitives.asymmetric import rsa
    from cryptography.x509.oid import NameOID

    key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    name = x509.Name([x509.NameAttribute(NameOID.COMMON_NAME, "Synthetic loopback CA")])
    current = datetime.now(timezone.utc)
    certificate = (
        x509.CertificateBuilder().subject_name(name).issuer_name(name).public_key(key.public_key())
        .serial_number(x509.random_serial_number()).not_valid_before(current - timedelta(minutes=1))
        .not_valid_after(current + timedelta(days=1))
        .add_extension(x509.BasicConstraints(ca=True, path_length=None), critical=True)
        .add_extension(x509.SubjectAlternativeName([x509.IPAddress(ip_address("127.0.0.1"))]), critical=False)
        .sign(key, hashes.SHA256())
    )
    cert_file, key_file = tmp_path / "p09d-ca.pem", tmp_path / "p09d-test-key.pem"
    cert_file.write_bytes(certificate.public_bytes(serialization.Encoding.PEM))
    key_file.write_bytes(key.private_bytes(serialization.Encoding.PEM, serialization.PrivateFormat.PKCS8,
                                           serialization.NoEncryption()))
    context = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER)
    context.load_cert_chain(cert_file, key_file)
    key_file.unlink()

    class TLSMailbox(ThreadingTCPServer):
        def get_request(self):
            raw, address = super().get_request()
            try:
                return context.wrap_socket(raw, server_side=True), address
            except OSError:
                raw.close()
                raise

    with TLSMailbox(("127.0.0.1", 0), Mailbox) as mailbox:
        mailbox.messages, mailbox.outcome = [], "accepted"
        thread = Thread(target=mailbox.serve_forever, daemon=True)
        thread.start()
        try:
            base = mail_settings(web[3], mailbox)
            config = Settings(**(base.model_dump() | {
                "activation_smtp_plaintext_loopback": False, "activation_smtp_tls": "implicit",
                "activation_public_origin": "https://activation.example.com",
            }))
            from secrets import token_urlsafe
            raw = token_urlsafe(32)
            transport = SMTPTransport(config)
            assert transport.deliver("receiver@example.com", raw).status == "FAILED"
            original = ssl.create_default_context
            monkeypatch.setattr(ssl, "create_default_context", lambda: original(cafile=cert_file))
            assert transport.deliver("receiver@example.com", raw).status == "ACCEPTED"
            assert message_link(mailbox).startswith("https://activation.example.com/activate?")
        finally:
            mailbox.shutdown()
            thread.join(5)


def test_responsive_form_in_chromium(tmp_path):
    import json
    import os
    import subprocess
    from urllib.parse import quote

    from app.activation.templates import ASSETS

    binary = os.environ.get("FITTRACK_P09_BROWSER")
    if not binary:
        pytest.skip("Configure FITTRACK_P09_BROWSER para comprobar el formulario en Chromium")
    markup = routes.form_page("sintetico@example.com", "").body.decode("utf-8")
    stylesheet = (ASSETS / "activation.css").read_text("utf-8")
    markup = markup.replace('<link rel="stylesheet" href="/activate/assets/activation.css">',
                            f"<style>{stylesheet}</style>")
    markup = re.sub(r"<script[^>]*>.*?</script>", "", markup)
    probe = """<!doctype html><body><script>
    const template = TEMPLATE;
    for (const width of [320, 390, 768, 1440]) {
      const frame = document.createElement('iframe');
      frame.width = width;
      frame.height = '1100';
      frame.onload = () => {
        const d = frame.contentDocument;
        const r = d.querySelector('.card').getBoundingClientRect();
        const button = d.querySelector('.primary').getBoundingClientRect();
        const mark = d.querySelector('.brand-mark');
        const email = d.querySelector('#registered-email');
        if (mark instanceof frame.contentWindow.SVGElement && mark.getBoundingClientRect().width > 0
            && email.readOnly && !email.name && frame.contentWindow.innerWidth === width && r.left >= 0 && r.right <= width
            && d.documentElement.scrollWidth === width && button.height >= 48)
          frame.setAttribute('data-layout', 'ok-' + width);
      };
      frame.srcdoc = template;
      document.body.append(frame);
    }
    </script></body>""".replace("TEMPLATE", json.dumps(markup))
    output = subprocess.run(
        [binary, "--headless", "--disable-gpu", "--disable-background-networking", "--no-first-run",
         "--virtual-time-budget=3000", f"--user-data-dir={tmp_path / 'browser'}",
         "--dump-dom", "data:text/html;charset=utf-8," + quote(probe)],
        capture_output=True, check=True, timeout=30,
    ).stdout.decode("utf-8")
    for width in (320, 390, 768, 1440):
        assert f'data-layout="ok-{width}"' in output
