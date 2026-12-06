from uuid import UUID, uuid4

import jwt
import pytest
from sqlalchemy import inspect, text
from sqlalchemy.orm import Session

from app.push.model import Device
from app.push.service import InvalidRegistration, dispatch
from app.routines import router as routine_routes
from app.routines.model import Routine
from tests.test_auth_postgres import api, database
from tests.test_coaching_postgres import call, gym
from tests.test_routines_postgres import assigned, body


def device(g, owner, installation, token):
    return call(g, "put", f"/devices/{installation}", owner,
                json={"platform": "ANDROID", "fcm_token": token})


def test_registration_rotation_transfer_and_isolation(gym):
    first, second = uuid4(), uuid4()
    token, replacement = uuid4().hex, uuid4().hex
    assert device(gym, "a", first, token).json() == {"installation_id": str(first)}
    assert device(gym, "a", first, token).status_code == 200
    assert device(gym, "a", second, token).status_code == 409
    assert device(gym, "a", first, replacement).status_code == 200
    assert device(gym, "a", second, token).status_code == 200
    assert device(gym, "t", first, token).status_code == 409
    assert device(gym, "t", first, replacement).status_code == 200
    with Session(gym[2]) as db:
        assert db.get(Device, first).user_id == UUID(gym[1]["t"]["user"]["id"])
        assert db.get(Device, second).user_id == UUID(gym[1]["a"]["user"]["id"])
    assert call(gym, "delete", f"/devices/{first}", "a").status_code == 404
    assert call(gym, "delete", f"/devices/{first}", "t").status_code == 204
    assert call(gym, "delete", f"/devices/{first}", "t").status_code == 404


def test_validation_and_authentication(gym, database):
    path = f"/api/v1/devices/{uuid4()}"
    data = {"platform": "ANDROID", "fcm_token": "private-test-token"}
    assert gym[0].put(path, json=data).status_code == 401
    assert gym[0].put(path, json=data, headers={"Authorization": "Bearer invalid"}).status_code == 401
    claims = jwt.decode(gym[1]["a"]["access_token"], options={"verify_signature": False})
    claims["exp"] = 1
    expired = jwt.encode(claims, database[0].jwt_secret_key.get_secret_value(), algorithm="HS256")
    assert gym[0].put(path, json=data, headers={"Authorization": f"Bearer {expired}"}).status_code == 401
    response = call(gym, "put", path.removeprefix("/api/v1"), "a", json=data | {"user_id": str(uuid4())})
    assert response.status_code == 422
    assert data["fcm_token"] not in response.text


def test_post_commit_dispatch_and_provider_failures(assigned, monkeypatch):
    g, _ = assigned
    valid, invalid, transient = uuid4(), uuid4(), uuid4()
    for installation in (valid, invalid, transient):
        assert device(g, "a", installation, installation.hex).status_code == 200
    assert device(g, "t", uuid4(), "trainer-token").status_code == 200
    seen = {}

    class Fake:
        def send(self, token, payload):
            with Session(g[2]) as independent:
                assert independent.get(Routine, UUID(payload["resource_id"])) is not None
            seen[token] = payload
            if token == invalid.hex:
                raise InvalidRegistration
            if token == transient.hex:
                raise RuntimeError("simulated provider failure")

    def delivery(db, event, recipient, resource):
        dispatch(db, event, recipient, resource, sender=Fake())

    monkeypatch.setattr(routine_routes, "dispatch", delivery)
    assert call(g, "post", "/routines", "a", json=body(g)).status_code == 403
    assert not seen
    response = call(g, "post", "/routines", "t", json=body(g))
    assert response.status_code == 201
    assert set(seen) == {valid.hex, invalid.hex, transient.hex}
    resource = response.json()["id"]
    assert seen[valid.hex] == {
        "event_type": "ROUTINE_ASSIGNED", "event_id": f"ROUTINE_ASSIGNED:{resource}",
        "destination": "ROUTINES", "recipient_id": g[1]["a"]["user"]["id"],
        "resource_id": resource,
    }
    with Session(g[2]) as db:
        assert db.get(Device, invalid) is None
        assert db.get(Device, transient) is not None


def test_commit_failure_prevents_dispatch(monkeypatch):
    monkeypatch.setattr(routine_routes.s, "create", lambda *args: object())

    class FailingTransaction:
        def commit(self):
            raise RuntimeError("simulated commit failure")

    with pytest.raises(RuntimeError, match="simulated commit failure"):
        routine_routes.create(None, type("Coach", (), {"id": uuid4()})(), FailingTransaction())


def test_coaching_dispatches_only_new_relationships(gym, monkeypatch):
    from app.coaching import router as coaching_routes
    from tests.test_coaching_postgres import link, send

    seen = []
    monkeypatch.setattr(coaching_routes, "dispatch",
                        lambda db, event, recipient, resource: seen.append((event, str(recipient), str(resource))))
    assigned = link(gym)
    assert send(gym).status_code == 409
    change = {"trainer_id": gym[1]["u"]["user"]["id"], "expected_relationship_id": assigned["id"]}
    changed = call(gym, "post", "/coaching/relationships/change", json=change)
    assert changed.status_code == 200
    assert seen == [
        ("COACHING_ASSIGNED", gym[1]["t"]["user"]["id"], assigned["id"]),
        ("COACHING_CHANGED", gym[1]["u"]["user"]["id"], changed.json()["id"]),
    ]


def test_push_schema(database):
    _, engine, _ = database
    with engine.connect() as connection:
        assert connection.scalar(text("select current_database()")) == "fittrack_test"
        assert connection.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"
        schema = inspect(connection)
        assert any(item["column_names"] == ["token"] for item in schema.get_unique_constraints("push_devices"))
        assert schema.get_foreign_keys("push_devices")[0]["referred_table"] == "users"
