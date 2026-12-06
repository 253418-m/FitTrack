"""Contact contract and persistence against the guarded PostgreSQL QA fixture."""
from datetime import datetime, timedelta, timezone
import json
import socket
import threading
import time
from urllib.request import Request, urlopen
from uuid import UUID, uuid4

from alembic import command
from alembic.config import Config
import jwt
import pytest
from sqlalchemy import delete, inspect, select, text
from sqlalchemy.exc import DataError, IntegrityError, OperationalError
from sqlalchemy.orm import Session
import uvicorn

from app.contact.model import ContactMessage
from app.core.security import ALGORITHM, AUDIENCE, ISSUER
from app.main import app
from app.users.model import User
from tests.test_auth_postgres import api, database, payload, register

PATH = "/api/v1/contact"
VALID = {"subject": "Solicitud de prueba", "message": "Necesito ayuda con mi cuenta."}


@pytest.fixture
def sender(api):
    client, ids, engine = api
    def create(role="ATHLETE"):
        key = uuid4().hex[:12]
        return register(client, ids, payload(f"contact_{key}", f"{key}@example.com", role, "María de prueba"))

    yield client, engine, create
    with Session(engine) as db:
        db.execute(delete(ContactMessage).where(ContactMessage.sender_id.in_(ids)))
        db.commit()


def authorization(account):
    return {"Authorization": f"Bearer {account['access_token']}"}


@pytest.mark.parametrize("role", ["ATHLETE", "TRAINER"])
def test_contact_commits_with_authenticated_identity(sender, role, caplog):
    client, engine, create = sender
    account = create(role)
    content = {"subject": "  " + "á" * 120 + " ", "message": "\tPrimera línea\nÚltima sesión.\n "}
    response = client.post(PATH, json=content, headers=authorization(account))
    assert response.status_code == 201
    receipt = response.json()
    assert set(receipt) == {"id", "created_at"}
    timestamp = datetime.fromisoformat(receipt["created_at"])
    assert timestamp.utcoffset() == timedelta(0)
    with Session(engine) as db:
        saved = db.get(ContactMessage, UUID(receipt["id"]))
        assert saved.sender_id == UUID(account["user"]["id"])
        assert (saved.sender_name, saved.sender_email) == (account["user"]["name"], account["user"]["email"])
        assert (saved.subject, saved.message, saved.created_at) == ("á" * 120, content["message"].strip(), timestamp)
    assert content["message"].strip() not in caplog.text


def test_exact_message_limit_is_accepted(sender):
    client, engine, create = sender
    account = create()
    value = " 🏋" * 1000
    value = "🧘" + value[1:]
    response = client.post(PATH, json=VALID | {"message": value}, headers=authorization(account))
    assert response.status_code == 201
    with Session(engine) as db:
        assert db.get(ContactMessage, UUID(response.json()["id"])).message == value


@pytest.mark.parametrize(("body", "field"), [
    ({"message": "Mensaje"}, "subject"),
    ({"subject": "Asunto"}, "message"),
    (VALID | {"subject": ""}, "subject"),
    (VALID | {"message": ""}, "message"),
    (VALID | {"subject": " \n\t "}, "subject"),
    (VALID | {"message": " \n\t "}, "message"),
    (VALID | {"subject": "á" * 121}, "subject"),
    (VALID | {"message": "🧘" * 2001}, "message"),
    (VALID | {"message": "\x00contenido"}, "message"),
    (VALID | {"sender_name": "Otra cuenta", "sender_email": "other@example.com"}, "request"),
    (VALID | {"user_id": str(UUID(int=1)), "role": "TRAINER"}, "request"),
])
def test_contact_rejects_bad_input_without_persistence(sender, body, field):
    client, engine, create = sender
    account = create()
    response = client.post(PATH, json=body, headers=authorization(account))
    assert response.status_code == 422
    error = response.json()["error"]
    assert error["code"] == "VALIDATION_ERROR"
    assert {issue["field"] for issue in error["details"]} == {field}
    assert "input" not in response.text
    with Session(engine) as db:
        assert_no_messages(db, account)


def assert_no_messages(db, account):
    assert db.scalar(select(ContactMessage.id).where(ContactMessage.sender_id == UUID(account["user"]["id"]))) is None


def test_contact_requires_valid_active_user(sender, database):
    client, engine, create = sender
    settings, _, _ = database
    account = create()
    owner = UUID(account["user"]["id"])
    now = datetime.now(timezone.utc)
    expired = jwt.encode(
        {"sub": str(owner), "iat": now - timedelta(minutes=3), "exp": now - timedelta(minutes=2),
         "iss": ISSUER, "aud": AUDIENCE},
        settings.jwt_secret_key.get_secret_value(), algorithm=ALGORITHM,
    )
    for headers in ({}, {"Authorization": "Bearer invalid"}, {"Authorization": f"Bearer {expired}"}):
        response = client.post(PATH, json=VALID, headers=headers)
        assert response.status_code == 401
        assert response.headers["WWW-Authenticate"] == "Bearer"
        assert response.json()["error"]["code"] == "UNAUTHENTICATED"
    with Session(engine) as db:
        db.get(User, owner).is_active = False
        db.commit()
    assert client.post(PATH, json=VALID, headers=authorization(account)).status_code == 401
    with Session(engine) as db:
        assert_no_messages(db, account)


def test_commit_failure_rolls_back_flushed_row_and_returns_503(sender, monkeypatch, caplog):
    client, engine, create = sender
    account = create()
    rolled_back = []
    rollback = Session.rollback

    def fail_commit(db):
        row = db.scalar(select(ContactMessage).where(ContactMessage.sender_id == UUID(account["user"]["id"])))
        assert row.message == VALID["message"]
        raise OperationalError(None, None, RuntimeError("test-only storage failure"))

    def record_rollback(db):
        rolled_back.append(True)
        rollback(db)

    with monkeypatch.context() as patch:
        patch.setattr(Session, "commit", fail_commit)
        patch.setattr(Session, "rollback", record_rollback)
        response = client.post(PATH, json=VALID, headers=authorization(account))
    assert response.status_code == 503
    assert response.json()["error"]["code"] == "SERVICE_UNAVAILABLE"
    assert "test-only storage failure" not in response.text
    assert VALID["message"] not in caplog.text
    assert rolled_back == [True]
    with Session(engine) as db:
        assert_no_messages(db, account)


@pytest.mark.parametrize(("overrides", "error"), [
    ({"sender_id": UUID(int=0)}, IntegrityError),
    ({"subject": " \n\t"}, IntegrityError),
    ({"message": ""}, IntegrityError),
    ({"subject": "x" * 121}, DataError),
    ({"message": "x" * 2001}, DataError),
    ({"sender_name": None}, IntegrityError),
])
def test_postgresql_constraints(sender, overrides, error):
    _, engine, create = sender
    account = create()
    values = dict(sender_id=UUID(account["user"]["id"]), sender_name="Fixture", sender_email="qa@example.com", **VALID)
    with Session(engine) as db:
        db.add(ContactMessage(**(values | overrides)))
        with pytest.raises(error):
            db.commit()
        db.rollback()
        assert_no_messages(db, account)


def test_migration_downgrade_refuses_to_drop_saved_messages(sender):
    client, engine, create = sender
    account = create()
    receipt = client.post(PATH, json=VALID, headers=authorization(account))
    assert receipt.status_code == 201
    config = Config("alembic.ini")
    with engine.connect() as connection:
        assert connection.scalar(text("select current_database()")) == "fittrack_test"
        connection.rollback()
        config.attributes["connection"] = connection
        with pytest.raises(RuntimeError, match="would lose administrative data or assigned folios"):
            command.downgrade(config, "f605habits02")
        assert inspect(connection).has_table("contact_messages")
        assert connection.scalar(select(ContactMessage.id).where(ContactMessage.id == UUID(receipt.json()["id"])))
        assert connection.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"


def test_openapi_contract(sender):
    client, _, _ = sender
    spec = client.get("/openapi.json").json()
    operation = spec["paths"][PATH]["post"]
    assert any("HTTPBearer" in scheme for scheme in operation["security"])
    assert set(operation["responses"]) == {"201", "401", "403", "422", "429", "500", "503"}
    assert operation["responses"]["201"]["content"]["application/json"]["schema"]["$ref"].endswith("/ContactReceipt")
    assert operation["responses"]["422"]["content"]["application/json"]["schema"]["$ref"].endswith("/ContactErrorResponse")
    schema = spec["components"]["schemas"]["ContactRequest"]
    assert schema["additionalProperties"] is False
    assert set(schema["required"]) == {"subject", "message"}
    assert schema["properties"]["subject"]["maxLength"] == 120
    assert schema["properties"]["message"]["maxLength"] == 2000


def test_authenticated_contact_over_real_tcp(sender):
    _, engine, create = sender
    account = create("TRAINER")
    with socket.socket() as listener:
        listener.bind(("127.0.0.1", 0))
        port = listener.getsockname()[1]
        server = uvicorn.Server(uvicorn.Config(app, log_level="critical", access_log=False))
        worker = threading.Thread(target=server.run, kwargs={"sockets": [listener]}, daemon=True)
        worker.start()
        try:
            deadline = time.monotonic() + 5
            while not server.started and time.monotonic() < deadline:
                time.sleep(0.025)
            assert server.started
            request = Request(
                f"http://127.0.0.1:{port}{PATH}", data=json.dumps(VALID).encode(), method="POST",
                headers=authorization(account) | {"Content-Type": "application/json"},
            )
            with urlopen(request, timeout=5) as response:
                assert response.status == 201
                receipt = json.load(response)
            with Session(engine) as db:
                saved = db.get(ContactMessage, UUID(receipt["id"]))
                assert saved.sender_id == UUID(account["user"]["id"])
                assert saved.message == VALID["message"]
        finally:
            server.should_exit = True
            worker.join(timeout=10)
