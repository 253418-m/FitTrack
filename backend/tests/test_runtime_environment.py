import os
from time import sleep
from uuid import uuid4

import pytest
from fastapi.testclient import TestClient
from pydantic import ValidationError

from app import gym_admin
from app.admin.mail import MailResult, get_activation_transport
from app.core.config import Settings
from app.db.session import database_url
from app.main import app


def settings(**changes):
    return Settings(_env_file=None, **({
        "database_url": "postgresql+psycopg://app@localhost:5432/fittrack_runtime",
        "jwt_secret_key": "unit-test-key-" * 4,
        "app_env": "development",
        "p09_isolated": False,
    } | changes))


@pytest.mark.parametrize("options", [
    {"app_env": "dev"},
    {"p09_isolated": True},
    {"app_env": "test", "p09_isolated": True, "fcm_enabled": True},
    {"app_env": "production", "activation_public_origin": "http://127.0.0.1"},
    {"app_env": "production", "activation_allow_http_loopback": True},
    {"app_env": "production", "activation_smtp_plaintext_loopback": True,
     "activation_smtp_host": "127.0.0.1"},
])
def test_unsafe_config_rejected(options):
    with pytest.raises(ValidationError):
        settings(**options)


def test_isolated_url_remains_restricted():
    url = "postgresql+psycopg://fittrack_p09_runner@127.0.0.1:55419/fittrack_p09_empty"
    assert database_url(settings(app_env="test", p09_isolated=True, database_url=url)).port == 55419
    for wrong in (url.replace("55419", "5432"), url.replace("p09_empty", "dev"),
                  url.replace("p09_runner", "wrong"), url + "?sslmode=disable"):
        with pytest.raises(RuntimeError):
            database_url(settings(app_env="test", p09_isolated=True, database_url=wrong))
    with pytest.raises(RuntimeError):
        database_url(settings(database_url=url))


def test_production_allows_fcm_and_verified_postgresql_tls():
    config = settings(app_env="production", fcm_enabled=True,
                      activation_public_origin="https://fittrack.example",
                      database_url="postgresql+psycopg://app@db.example/fittrack?sslmode=verify-full")
    assert config.fcm_enabled
    assert database_url(config).query["sslmode"] == "verify-full"
    with pytest.raises(RuntimeError, match="verify-full"):
        database_url(settings(app_env="production"))


@pytest.mark.skipif(os.environ.get("FITTRACK_RUNTIME_SMOKE") != "1",
                    reason="Requires a freshly migrated, disposable runtime database")
def test_runtime_admin_activation_and_auth(monkeypatch):
    from app.db.session import get_engine
    from sqlalchemy import text

    monkeypatch.setenv("ACTIVATION_RESEND_SECONDS", "1")
    engine = get_engine()
    with engine.connect() as connection:
        assert connection.execute(text("""
            SELECT current_database(), current_user, current_setting('cluster_name'), rolsuper
            FROM pg_roles WHERE rolname = current_user
        """)).one() == ("fittrack_runtime_smoke", "runtime_runner", "fittrack_runtime_smoke", False)

    email = "operator@example.com"
    password = "synthetic-test-password"
    answers = iter(("Operator", email, "operator"))
    monkeypatch.setattr("builtins.input", lambda _: next(answers))
    monkeypatch.setattr(gym_admin, "getpass", lambda _: password)
    monkeypatch.setattr(gym_admin, "getlogin", lambda: "synthetic-operator")
    monkeypatch.setattr("sys.argv", ["gym_admin", "provision-admin"])
    gym_admin.main()

    links = []

    class CapturingTransport:
        def deliver(self, email, token):
            links.append(token)
            return MailResult("ACCEPTED")

    monkeypatch.setitem(app.dependency_overrides, get_activation_transport, CapturingTransport)
    with TestClient(app, base_url="https://fittrack.example") as client:
        assert client.post("/api/v1/auth/register", json={}).status_code == 410
        prefix = "/api/v1/admin"
        assert client.get(prefix + "/summary").status_code == 401
        login = client.post("/api/v1/auth/login", json={"email": email, "password": password})
        client.headers["Authorization"] = "Bearer " + login.json()["access_token"]
        assert client.get(prefix + "/summary").status_code == 200
        users = prefix + "/users"

        def mutate(path, data=None):
            return client.post(path, json=data, headers={"Idempotency-Key": str(uuid4())})

        created = mutate(users, {"name": "Synthetic athlete", "email": "athlete@example.com",
                                 "role": "ATHLETE"})
        assert created.status_code == 201
        user = users + "/" + created.json()["user_id"]
        assert client.get(users).status_code == 200
        assert client.get(user).status_code == 200
        assert mutate(user + "/deactivate", {"reason": "Smoke test"}).status_code == 200
        assert mutate(user + "/reactivate", {"reason": "Smoke test"}).status_code == 200
        sleep(1.05)
        assert mutate(user + "/activation/resend").status_code == 200
        form = client.get("/activate", params={"token": links[-1]})
        assert form.status_code == 200
        assert form.headers["referrer-policy"] == "origin"
        assert form.headers["cache-control"] == "no-store"
        assert "frame-ancestors 'none'" in form.headers["content-security-policy"]
        assert '<meta name="referrer"' not in form.text
        fields = {"token": links[-1], "username": "athlete", "password": password,
                  "password_confirmation": password}
        for rejected in ({"Origin": "null", "Sec-Fetch-Site": "same-origin"},
                         {"Origin": "https://external.example"},
                         {"Origin": "https://fittrack.example", "Sec-Fetch-Site": "cross-site"}):
            assert client.post("/activate", data=fields, headers=rejected).status_code == 403
        invalid = client.post("/activate", data=fields | {"password_confirmation": "mismatch"},
                              headers={"Origin": "https://fittrack.example"})
        assert invalid.status_code == 422
        assert invalid.headers["referrer-policy"] == "origin"
        assert client.get("http://fittrack.example/activate", params={"token": links[-1]}).status_code == 503
        confirmed = client.post("/activate", data={"token": links[-1], "username": "athlete",
                                "password": password, "password_confirmation": password},
                                headers={"Origin": "https://fittrack.example"}, follow_redirects=False)
        assert confirmed.status_code == 303
        assert confirmed.headers["referrer-policy"] == "no-referrer"
        assert client.get(confirmed.headers["location"]).status_code == 200
        assert client.get("/activate", params={"token": links[-1]}).status_code == 404
        athlete = client.post("/api/v1/auth/login",
                              json={"email": "athlete@example.com", "password": password})
        client.headers["Authorization"] = "Bearer " + athlete.json()["access_token"]
        assert client.get(prefix + "/summary").status_code == 403
