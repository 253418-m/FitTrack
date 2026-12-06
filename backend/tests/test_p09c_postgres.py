"""P09.C HTTP contracts and concurrency against the guarded P09 PostgreSQL cluster."""

from concurrent.futures import ThreadPoolExecutor
from datetime import timedelta
from hashlib import sha256
import socket
import sys
from threading import Event, Thread
from time import monotonic, sleep
from uuid import UUID, uuid4

import httpx
import jwt
import pytest
import uvicorn
from alembic import command
from fastapi.testclient import TestClient
from sqlalchemy import func, select
from sqlalchemy.orm import Session

from app import gym_admin
from app.admin.mail import MailResult, get_activation_transport
from app.admin.model import ActivationEmailAttempt, ActivationToken, AdminOperation, SportAuthorization
from app.admin import operator
from app.admin.schemas import PrivateCredentials
from app.coaching.model import TrainerAthlete, TrainerCapacity
from app.core.config import get_settings
from app.core.security import hash_password
from app.db.session import get_db
from tests.legacy_accounts import historical_account, historical_invitation
from app.main import app
from app.push.model import Device
from app.routines.model import Routine
from app.routines.service import gym_today
from app.users.model import User
from tests.test_p09b_postgres import HEAD, migration, new_user, sandbox

ROOT = "/api/v1"
ADMIN = ROOT + "/admin"
SECRET = "synthetic-account-password"
REASON = {"reason": "Prueba sintética"}


class FakeMail:
    def __init__(self, engine):
        self.engine = engine
        self.digests = []
        self.fail = False
        self.timeout = False

    def deliver(self, email, token):
        digest = sha256(token.encode("ascii")).hexdigest()
        with Session(self.engine) as db:
            assert db.scalar(select(ActivationToken.id).where(ActivationToken.digest == digest)) is not None
        self.digests.append(digest)
        if self.timeout:
            raise TimeoutError("Fallo sintético")
        return MailResult("FAILED" if self.fail else "ACCEPTED")


@pytest.fixture
def qa(sandbox):
    engine, _, _ = sandbox
    migration(engine, command.upgrade, HEAD)
    settings = get_settings()
    assert settings.p09_isolated and not settings.fcm_enabled
    mail = FakeMail(engine)

    def db():
        with Session(engine, expire_on_commit=False) as session:
            yield session

    app.dependency_overrides[get_db] = db
    app.dependency_overrides[get_settings] = lambda: settings
    app.dependency_overrides[get_activation_transport] = lambda: mail
    try:
        with TestClient(app, raise_server_exceptions=False) as client:
            yield client, engine, mail, settings
    finally:
        app.dependency_overrides.clear()


def admin(qa):
    client, engine, _, _ = qa
    with Session(engine) as db, db.begin():
        user_id = operator.provision(db, PrivateCredentials(
            name="Admin sintético", email="admin@example.com", username="p09admin", password=SECRET,
        ), "synthetic-operator")
    result = login(client, "admin@example.com")
    assert result.status_code == 200, result.json()
    return user_id, headers(result.json())


def login(client, email, password=SECRET):
    return client.post(ROOT + "/auth/login", json={"email": email, "password": password})


def headers(body):
    return {"Authorization": "Bearer " + body["access_token"]}


def with_key(auth, key=None):
    return auth | {"Idempotency-Key": str(key or uuid4())}


def data(role="ATHLETE", name="Persona sintética"):
    return {"name": name, "email": f"{uuid4().hex}@example.com", "role": role}


def legacy(qa, role, payload=None):
    client, engine, _, settings = qa
    payload = data(role) if payload is None else payload
    with Session(engine) as db, db.begin():
        historical_account(db, role, name=payload["name"], username="u" + uuid4().hex[:12],
                           email=payload["email"], password=SECRET)
    result = login(client, payload["email"])
    assert result.status_code == 200, result.json()
    return result.json()


def post_action(client, auth, target, action, key=None, body=REASON):
    return client.post(f"{ADMIN}/users/{target}/{action}", headers=with_key(auth, key), json=body)


def test_login_versions_and_cli_recovery(qa, monkeypatch):
    client, engine, _, settings = qa
    admin_id, auth = admin(qa)
    path = ROOT + "/users/me"
    assert client.get(path, headers=auth).json()["role"] == "ADMIN"
    claims = jwt.decode(auth["Authorization"].split()[1], options={"verify_signature": False})
    for version in (None, True, "0", -1, 1):
        changed = claims.copy()
        changed.pop("session_version")
        if version is not None:
            changed["session_version"] = version
        signed = jwt.encode(changed, settings.jwt_secret_key.get_secret_value(), algorithm="HS256")
        assert client.get(path, headers=headers({"access_token": signed})).status_code == 401
    signed = jwt.encode(claims | {"exp": 1}, settings.jwt_secret_key.get_secret_value(), algorithm="HS256")
    assert client.get(path, headers=headers({"access_token": signed})).status_code == 401
    pending = data()
    assert client.post(ADMIN + "/users", headers=with_key(auth), json=pending).status_code == 201
    wrong = login(client, "admin@example.com", "incorrecta")
    assert wrong.status_code == 401 and login(client, pending["email"]).json() == wrong.json()

    monkeypatch.setattr(gym_admin, "getlogin", lambda: "synthetic-operator")
    monkeypatch.setattr("builtins.input", lambda _, values=iter(["Nuevo nombre", "new@example.com", "new_admin"]): next(values))
    monkeypatch.setattr(gym_admin, "getpass", lambda _: SECRET)
    monkeypatch.setattr(sys, "argv", ["gym_admin", "recover-admin", "--reason", "Prueba"])
    # The CLI runs against the sandbox schema supplied by this test's SQLAlchemy engine.
    from pydantic import SecretStr

    cli_settings = settings.model_copy(update={
        "database_url": SecretStr(engine.url.render_as_string(hide_password=False)),
    })
    monkeypatch.setattr(gym_admin, "Settings", lambda: cli_settings)
    monkeypatch.setattr(gym_admin, "create_engine", lambda *_args, **_kw: engine)
    gym_admin.main()
    assert client.get(path, headers=auth).status_code == 401
    assert login(client, "new@example.com").json()["user"]["id"] == str(admin_id)
    with Session(engine) as db:
        assert db.get(User, admin_id).session_version == 1
        assert db.scalar(select(AdminOperation.operator_ref).where(AdminOperation.action == "RECOVER_ADMIN")) == "synthetic-operator"


def test_role_matrix_and_contact(qa):
    client, _, _, _ = qa
    admin_id, auth = admin(qa)
    athlete = legacy(qa, "ATHLETE")
    trainer = legacy(qa, "TRAINER")
    target = athlete["user"]["id"]
    for verb, route, payload in [
        ("get", "/summary", None), ("get", "/users", None), ("get", f"/users/{target}", None),
        ("post", "/users", data()), ("post", f"/users/{target}/activation/resend", None),
        ("post", f"/users/{target}/deactivate", REASON), ("post", f"/users/{target}/reactivate", REASON),
    ]:
        for actor, expected in [({}, 401), (headers(athlete), 403), (headers(trainer), 403)]:
            assert client.request(verb, ADMIN + route, headers=with_key(actor), json=payload).status_code == expected
    for route in ("/trainers", "/routines", "/habits/history", "/coaching/capacity", "/trainers/me/reviews"):
        assert client.get(ROOT + route, headers=auth).status_code == 403
    assert client.put(ROOT + f"/devices/{uuid4()}", headers=auth, json={"platform": "ANDROID", "fcm_token": "test"}).status_code == 403
    assert client.post(ROOT + "/contact", headers=auth, json={"subject": "Prueba", "message": "Consulta sintética"}).status_code == 201
    assert client.get(ADMIN + f"/users/{admin_id}", headers=auth).status_code == 404
    assert post_action(client, auth, admin_id, "deactivate").status_code == 404
    assert client.get(ROOT + "/trainers", headers=headers(athlete)).status_code == 200


@pytest.mark.parametrize(
    ("athlete_limit", "trainer_limit", "athlete_available", "trainer_available"),
    [(5, 4, (3, 3), (3, 3)), (2, 1, (0, 0), (0, 0)), (1, 1, (0, 0), (0, 0))],
    ids=["normal", "exhausted", "reduced"],
)
def test_summary_capacity_by_role(qa, monkeypatch, athlete_limit, trainer_limit,
                                  athlete_available, trainer_available):
    client, engine, _, settings = qa
    _, auth = admin(qa)
    with Session(engine) as db, db.begin():
        athlete_id = str(new_user(db, role="ATHLETE").id)
        new_user(db, role="TRAINER", status="INACTIVE")

    for role in ("ATHLETE", "TRAINER"):
        assert client.post(ADMIN + "/users", headers=with_key(auth), json=data(role)).status_code == 201
        with Session(engine) as db, db.begin():
            historical_invitation(db, role)

    reduced = settings.model_copy(update={"gym_athlete_limit": athlete_limit, "gym_trainer_limit": trainer_limit})
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: reduced)
    response = client.get(ADMIN + "/summary", headers=auth)
    assert response.status_code == 200
    summary = response.json()
    assert (summary["registered_athletes"], summary["registered_trainers"]) == (2, 2)
    assert (summary["active"], summary["pending_activation"], summary["inactive"]) == (1, 2, 1)
    assert athlete_id in {user["id"] for user in summary["recent_users"]}

    for role, limit, occupied, (operational, target) in (
        ("ATHLETE", athlete_limit, 2, athlete_available),
        ("TRAINER", trainer_limit, 1, trainer_available),
    ):
        assert summary["capacity_by_role"][role] == {
            "limit": limit, "occupied": occupied, "legacy_reserved": 0,
            "operational_available": operational, "target_available": target,
        }
        assert summary["operational_available_by_role"][role] == operational
        assert summary["available_by_role"][role] == target
        assert summary["legacy_reserved_by_role"][role] == 0


def test_registration_summary_search_replay_and_mail(qa):
    client, engine, mail, _ = qa
    _, auth = admin(qa)
    assert client.get(ADMIN + "/summary", headers=auth).json()["recent_users"] == []
    payload = data("TRAINER", "Persona 100%_")
    key = uuid4()
    first = client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload)
    assert first.status_code == 201, first.json()
    receipt = first.json()
    assert receipt["folio"].startswith("CON-") and receipt["account_status"] == "PENDING_ACTIVATION"
    assert receipt["email_attempt"]["status"] == "ACCEPTED"
    assert client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload).json() == receipt
    assert client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload | {"name": "Otra"}).json()["error"]["code"] == "IDEMPOTENCY_CONFLICT"
    assert client.post(ADMIN + "/users", headers=with_key(auth), json=payload).json()["error"]["code"] == "EMAIL_CONFLICT"
    for body in (payload | {"role": "ADMIN"}, payload | {"password": SECRET}, payload | {"name": " "}):
        assert client.post(ADMIN + "/users", headers=with_key(auth), json=body).status_code == 422
    mail.timeout = True
    second = client.post(ADMIN + "/users", headers=with_key(auth), json=data())
    assert second.status_code == 201 and second.json()["email_attempt"]["status"] == "UNKNOWN"
    assert len(mail.digests) == 2
    summary = client.get(ADMIN + "/summary", headers=auth).json()
    assert summary["registered_trainers"] == summary["registered_athletes"] == 1
    assert summary["pending_activation"] == 2
    assert client.get(ADMIN + "/users", headers=auth, params={"query": "%_"}).json()["total"] == 1
    assert client.get(ADMIN + "/users", headers=auth, params={"role": "TRAINER", "offset": 1}).json() == {"total": 1, "items": []}
    detail = client.get(ADMIN + "/users/" + receipt["user_id"], headers=auth).json()
    assert detail["last_email_attempt"] == receipt["email_attempt"]
    assert not {"password_hash", "digest", "token", "access_token"} & detail.keys()
    with Session(engine) as db:
        uid = UUID(receipt["user_id"])
        user = db.get(User, uid)
        assert user.username is user.password_hash is None
        assert db.get(TrainerCapacity, uid).capacity == 10
        assert db.get(SportAuthorization, uid).origin == "ADMIN_REGISTRATION"


def test_resend_limit_rotation_and_reactivation_without_credentials(qa):
    client, engine, mail, _ = qa
    _, auth = admin(qa)
    created = client.post(ADMIN + "/users", headers=with_key(auth), json=data()).json()
    user_id = created["user_id"]
    path = f"{ADMIN}/users/{user_id}/activation/resend"
    assert client.post(path, headers=with_key(auth)).status_code == 429
    with Session(engine) as db, db.begin():
        token = db.scalar(select(ActivationToken))
        token.issued_at -= timedelta(minutes=2)
        token.expires_at -= timedelta(minutes=2)
    key = uuid4()
    response = client.post(path, headers=with_key(auth, key))
    assert response.status_code == 200, response.json()
    assert client.post(path, headers=with_key(auth, key)).json() == response.json()
    assert len(mail.digests) == 2
    with Session(engine) as db:
        old, new = db.scalars(select(ActivationToken).order_by(ActivationToken.issued_at)).all()
        assert old.revoked_at and new.expires_at - new.issued_at == timedelta(hours=24)
        assert new.digest in mail.digests
    assert post_action(client, auth, user_id, "deactivate").json()["account_status"] == "INACTIVE"
    back = post_action(client, auth, user_id, "reactivate").json()
    assert back["account_status"] == "PENDING_ACTIVATION" and back["email_attempt"] is None
    with Session(engine) as db:
        assert all(t.revoked_at for t in db.scalars(select(ActivationToken)))
        assert db.get(User, UUID(user_id)).session_version == 1


def test_deactivate_rollback_history_and_revocation(qa, monkeypatch):
    client, engine, _, _ = qa
    _, auth = admin(qa)
    a, t = legacy(qa, "ATHLETE"), legacy(qa, "TRAINER")
    aid, tid = a["user"]["id"], t["user"]["id"]
    aauth, tauth = headers(a), headers(t)
    assert client.post(ROOT + "/coaching/relationships", headers=aauth, json={"trainer_id": tid}).status_code == 201
    def routine(days):
        response = client.post(ROOT + "/routines", headers=tauth, json={
            "athlete_id": aid, "scheduled_date": str(gym_today() + timedelta(days=days)),
            "name": "Prueba", "muscle_group": "General", "level": "Principiante", "duration_minutes": 10,
            "exercises": [{"name": "Prueba", "sets": 1, "repetitions": 1, "position": 0}],
        })
        assert response.status_code == 201, response.json()
        return response.json()["id"]

    completed = routine(0)
    future = routine(1)
    assert client.post(ROOT + f"/routines/{completed}/complete", headers=aauth).status_code == 200
    assert client.put(ROOT + f"/devices/{uuid4()}", headers=aauth, json={"platform": "ANDROID", "fcm_token": "test"}).status_code == 200
    from app.admin import service
    original = service.record
    with monkeypatch.context() as patch:
        def fail(*args, **kwargs):
            original(*args, **kwargs)
            raise RuntimeError("Fallo previo al commit")
        patch.setattr(service, "record", fail)
        assert post_action(client, auth, aid, "deactivate").status_code == 500
    assert client.get(ROOT + "/users/me", headers=aauth).status_code == 200
    key = uuid4()
    result = post_action(client, auth, aid, "deactivate", key)
    assert result.status_code == 200, result.json()
    assert client.get(ROOT + "/users/me", headers=aauth).status_code == 401
    assert login(client, a["user"]["email"]).status_code == 401
    assert post_action(client, auth, aid, "reactivate").json()["account_status"] == "ACTIVE"
    assert post_action(client, auth, aid, "deactivate", key).json() == result.json()
    assert client.get(ROOT + "/users/me", headers=aauth).status_code == 401
    with Session(engine) as db:
        assert db.get(User, UUID(aid)).session_version == 1
        assert db.scalar(select(TrainerAthlete)).end_reason == "ACCOUNT_DEACTIVATED"
        assert db.scalar(select(TrainerAthlete)).ended_by is None
        assert db.get(Routine, UUID(future)).cancelled_at is not None
        assert db.get(Routine, UUID(completed)).cancelled_at is None
        assert db.scalar(select(func.count()).select_from(Device)) == 0


def test_same_key_race_and_retired_legacy_capacity(qa, monkeypatch):
    client, engine, mail, settings = qa
    _, auth = admin(qa)
    tight = settings.model_copy(update={"gym_athlete_limit": 2})
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: tight)
    with Session(engine) as db, db.begin():
        _, code = historical_invitation(db, "ATHLETE")
    key, payload = uuid4(), data()
    with ThreadPoolExecutor(2) as pool:
        results = list(pool.map(lambda _: client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload), range(2)))
    assert all(r.status_code == 201 for r in results)
    assert len({r.json()["user_id"] for r in results}) == len(mail.digests) == 1
    assert client.post(ADMIN + "/users", headers=with_key(auth), json=data()).status_code == 201
    assert client.post(ADMIN + "/users", headers=with_key(auth), json=data()).json()["error"]["code"] == "GYM_CAPACITY_REACHED"
    old = client.post(ROOT + "/auth/register", json={"name": "Histórico", "email": f"{uuid4().hex}@example.com",
        "username": "historical_qa", "password": SECRET, "password_confirmation": SECRET, "invitation_code": code,
    })
    assert old.status_code == 410 and old.json()["error"]["code"] == "FEATURE_RETIRED"
    summary = client.get(ADMIN + "/summary", headers=auth).json()
    assert summary["available_by_role"]["ATHLETE"] == summary["operational_available_by_role"]["ATHLETE"] == 0


def test_device_mutation_revalidates_after_deactivation(qa, monkeypatch):
    client, _, _, _ = qa
    _, auth = admin(qa)
    athlete = legacy(qa, "ATHLETE")
    from app.push import router as devices
    ready, resume = Event(), Event()
    original = devices.revalidate_session

    def paused(*args, **kwargs):
        ready.set()
        assert resume.wait(5)
        return original(*args, **kwargs)

    monkeypatch.setattr(devices, "revalidate_session", paused)
    with ThreadPoolExecutor(1) as pool:
        attempt = pool.submit(client.put, ROOT + f"/devices/{uuid4()}", headers=headers(athlete),
                              json={"platform": "ANDROID", "fcm_token": "synthetic"})
        try:
            assert ready.wait(5)
            assert post_action(client, auth, athlete["user"]["id"], "deactivate").status_code == 200
        finally:
            resume.set()
        assert attempt.result().status_code == 401


def test_regularization_is_explicit_and_preserves_login_scope(qa):
    client, engine, _, _ = qa
    with Session(engine) as db, db.begin():
        user = User(name="Histórico", role="TRAINER", email="legacy@example.com",
                    username="legacy_qa", password_hash=hash_password(SECRET))
        db.add(user)
        db.flush()
        uid = user.id
    auth = headers(login(client, "legacy@example.com").json())
    assert client.get(ROOT + "/users/me", headers=auth).status_code == 200
    assert client.get(ROOT + "/coaching/capacity", headers=auth).status_code == 403
    _, admin_auth = admin(qa)
    assert client.get(ADMIN + f"/users/{uid}", headers=admin_auth).json()["last_email_attempt"] is None
    assert post_action(client, admin_auth, uid, "deactivate").status_code == 200
    assert post_action(client, admin_auth, uid, "reactivate").status_code == 200
    auth = headers(login(client, "legacy@example.com").json())
    assert client.get(ROOT + "/coaching/capacity", headers=auth).status_code == 403
    with Session(engine) as db, db.begin():
        operator.regularize(db, uid, "synthetic-operator", "Verificación sintética")
    assert client.get(ROOT + "/coaching/capacity", headers=auth).status_code == 200
    with Session(engine) as db:
        evidence = db.get(SportAuthorization, uid)
        assert evidence.origin == "OPERATOR_REGULARIZATION" and evidence.operator_ref == "synthetic-operator"


def test_timeout_before_mail_replays_pending_receipt(qa, monkeypatch):
    client, engine, mail, _ = qa
    _, auth = admin(qa)
    from app.admin import service
    key = uuid4()
    payload = data()
    with monkeypatch.context() as patch:
        def lost_response(*args):
            raise RuntimeError("Interrupción sintética antes de reclamar el correo")

        patch.setattr(service, "send_after_commit", lost_response)
        assert client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload).status_code == 500
    response = client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload)
    assert response.status_code == 201 and response.json()["email_attempt"]["status"] == "PENDING"
    assert not mail.digests
    with Session(engine) as db:
        assert db.scalar(select(func.count()).select_from(User).where(User.email == payload["email"])) == 1


@pytest.mark.parametrize(("role", "limit_setting"), [("ATHLETE", "gym_athlete_limit"), ("TRAINER", "gym_trainer_limit")])
def test_last_seat_races_for_creation_and_reactivation(qa, monkeypatch, role, limit_setting):
    client, _, _, settings = qa
    _, auth = admin(qa)
    monkeypatch.setitem(app.dependency_overrides, get_settings, lambda: settings.model_copy(update={limit_setting: 1}))

    def create(_):
        return client.post(ADMIN + "/users", headers=with_key(auth), json=data(role))

    def statuses(work, inputs):
        with ThreadPoolExecutor(2) as pool:
            return list(pool.map(work, inputs))

    first = statuses(create, range(2))
    assert sorted(response.status_code for response in first) == [201, 409]
    a = next(response.json()["user_id"] for response in first if response.status_code == 201)
    assert post_action(client, auth, a, "deactivate").status_code == 200
    b = create(0).json()["user_id"]
    assert post_action(client, auth, b, "deactivate").status_code == 200
    results = statuses(lambda uid: post_action(client, auth, uid, "reactivate"), [a, b])
    assert sorted(response.status_code for response in results) == [200, 409]


def test_coaching_mutation_revalidates_after_waiting_for_lock(qa, monkeypatch):
    client, _, _, _ = qa
    _, auth = admin(qa)
    athlete = legacy(qa, "ATHLETE")
    trainer = legacy(qa, "TRAINER")
    from app.coaching import service
    ready, resume = Event(), Event()
    lock = service.lock_coaching

    def paused(db):
        ready.set()
        assert resume.wait(5)
        return lock(db)

    monkeypatch.setattr(service, "lock_coaching", paused)
    with ThreadPoolExecutor(1) as pool:
        request = pool.submit(
            client.post, ROOT + "/coaching/relationships", headers=headers(athlete),
            json={"trainer_id": trainer["user"]["id"]},
        )
        try:
            assert ready.wait(5)
            assert post_action(client, auth, athlete["user"]["id"], "deactivate").status_code == 200
        finally:
            resume.set()
        assert request.result().status_code == 401


def test_cli_provision_and_regularize(qa, monkeypatch, capsys):
    from pydantic import SecretStr

    client, engine, _, settings = qa
    cli_settings = settings.model_copy(update={
        "database_url": SecretStr(engine.url.render_as_string(hide_password=False)),
    })
    monkeypatch.setattr(gym_admin, "Settings", lambda: cli_settings)
    monkeypatch.setattr(gym_admin, "create_engine", lambda *_args, **_kw: engine)
    monkeypatch.setattr(gym_admin, "getlogin", lambda: "synthetic-operator")
    monkeypatch.setattr(gym_admin, "getpass", lambda _: SECRET)
    monkeypatch.setattr(sys, "argv", ["gym_admin", "provision-admin"])
    for expect_reject in (False, True):
        values = iter(["Admin de prueba", "cli@example.com" if not expect_reject else "other@example.com",
                       "cli_admin" if not expect_reject else "cli_other"])
        monkeypatch.setattr("builtins.input", lambda _, values=values: next(values))
        if expect_reject:
            with pytest.raises(SystemExit):
                gym_admin.main()
        else:
            gym_admin.main()
    assert SECRET not in capsys.readouterr().out
    assert login(client, "cli@example.com").json()["user"]["role"] == "ADMIN"
    with Session(engine) as db, db.begin():
        user = User(name="Histórico", role="TRAINER", email="cli_legacy@example.com",
                    username="cli_legacy", password_hash=hash_password(SECRET))
        db.add(user)
        db.flush()
        uid = user.id
    monkeypatch.setattr(sys, "argv", ["gym_admin", "regularize-membership", str(uid), "--reason", "Verificado en QA"])
    gym_admin.main()
    with Session(engine) as db:
        assert db.get(SportAuthorization, uid).origin == "OPERATOR_REGULARIZATION"
        assert set(db.scalars(select(AdminOperation.action))) == {"PROVISION_ADMIN", "REGULARIZE"}


def test_concurrent_resend_replays_once(qa):
    client, engine, mail, _ = qa
    _, auth = admin(qa)
    result = client.post(ADMIN + "/users", headers=with_key(auth), json=data())
    uid = result.json()["user_id"]
    with Session(engine) as db, db.begin():
        previous = db.scalar(select(ActivationToken))
        previous.issued_at -= timedelta(minutes=2)
        previous.expires_at -= timedelta(minutes=2)
    path = f"{ADMIN}/users/{uid}/activation/resend"
    key = uuid4()
    with ThreadPoolExecutor(2) as pool:
        replies = list(pool.map(lambda _: client.post(path, headers=with_key(auth, key)), range(2)))
    assert all(response.status_code == 200 for response in replies)
    assert len({response.json()["email_attempt"]["id"] for response in replies}) == 1
    assert len(mail.digests) == 2
    with Session(engine) as db:
        assert db.scalar(select(func.count()).select_from(ActivationToken)) == 2


def test_recovered_admin_cannot_replay_with_old_version(qa):
    client, engine, mail, _ = qa
    uid, auth = admin(qa)
    payload, key = data(), uuid4()
    first = client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload)
    assert first.status_code == 201
    with Session(engine) as db, db.begin():
        assert operator.recover(db, PrivateCredentials(
            name="Cuenta recuperada", username="p09admin", email="admin@example.com", password=SECRET,
        ), "synthetic-operator", "Prueba de revocación") == uid
    assert client.post(ADMIN + "/users", headers=with_key(auth, key), json=payload).status_code == 401
    fresh = headers(login(client, "admin@example.com").json())
    assert client.post(ADMIN + "/users", headers=with_key(fresh, key), json=payload).json() == first.json()
    assert len(mail.digests) == 1


def test_default_mail_transport_reports_known_failure(qa, monkeypatch):
    client, engine, mail, _ = qa
    _, auth = admin(qa)
    monkeypatch.delitem(app.dependency_overrides, get_activation_transport)
    response = client.post(ADMIN + "/users", headers=with_key(auth), json=data())
    assert response.status_code == 201
    assert response.json()["email_attempt"]["status"] == "FAILED" and not mail.digests
    with Session(engine) as db:
        assert db.scalar(select(ActivationEmailAttempt.error_code)) == "TRANSPORT_DISABLED"


def test_operational_database_target_is_rejected_before_connect(qa, monkeypatch):
    from pydantic import SecretStr
    from app.db import session

    _, _, _, settings = qa
    blocked = settings.model_copy(update={
        "database_url": SecretStr("postgresql+psycopg://fittrack_p09_runner@127.0.0.1:55419/fittrack_dev"),
    })
    session.get_engine.cache_clear()
    with monkeypatch.context() as patch:
        patch.setattr(session, "get_settings", lambda: blocked)
        patch.setattr(session, "create_engine", lambda *_a, **_kw: pytest.fail("No debe abrir una conexión"))
        with pytest.raises(RuntimeError, match="solo admite"):
            with TestClient(app):
                pass
    session.get_engine.cache_clear()


def test_loopback_http_and_openapi(qa):
    _, auth = admin(qa)
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
        server = uvicorn.Server(uvicorn.Config(app, log_level="warning", access_log=False))
        thread = Thread(target=server.run, kwargs={"sockets": [listener]}, daemon=True)
        thread.start()
        try:
            deadline = monotonic() + 8
            while not server.started and thread.is_alive() and monotonic() < deadline:
                sleep(0.02)
            assert server.started
            with httpx.Client(base_url=f"http://127.0.0.1:{port}", timeout=5) as client:
                schema = client.get("/openapi.json").json()
                assert set(schema["paths"]["/activate"]) == {"get", "post"}
                assert set(schema["paths"]["/activate/success"]) == {"get"}
                assert sum(len(methods) for path, methods in schema["paths"].items() if path.startswith(ADMIN)) == 7
                result = client.post(ADMIN + "/users", headers=with_key(auth), json=data())
                assert result.status_code == 201 and result.json()["email_attempt"]["status"] == "ACCEPTED"
        finally:
            server.should_exit = True
            thread.join(8)
            assert not thread.is_alive()
