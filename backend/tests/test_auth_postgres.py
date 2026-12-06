"""Pruebas reales solo sobre fittrack_test local; nunca usan SQLite ni fittrack_dev."""
from concurrent.futures import ThreadPoolExecutor
from uuid import UUID, uuid4

import pytest
from alembic import command
from alembic.config import Config
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, inspect, text
from sqlalchemy.exc import IntegrityError
from sqlalchemy.engine import make_url
from sqlalchemy.orm import Session, sessionmaker

from app.auth.dependencies import require_roles
from app.core.config import Settings, get_settings
from app.core.errors import ApiError
from app.db.session import get_db
from app.main import app
from app.users.model import User, UserRole
from app.invitations.model import GymInvitation
from app.admin.service import apply_deactivation
from app.auth.registration_limit import RegistrationLimiter
from tests.legacy_accounts import historical_account, historical_invitation

PASSWORD = "contraseña-ficticia-larga"


@pytest.fixture(scope="module")
def database():
    try:
        settings = Settings()
    except Exception:
        pytest.skip("Faltan variables locales de PostgreSQL/JWT para integración")
    if settings.test_database_url is None:
        pytest.skip("TEST_DATABASE_URL no configurada")
    development = make_url(settings.database_url.get_secret_value())
    testing = make_url(settings.test_database_url.get_secret_value())
    from app.db.session import isolated_url

    isolated_url(settings)
    isolated_url(settings.model_copy(update={"database_url": settings.test_database_url}))
    assert testing.database == "fittrack_test"
    assert development.database != testing.database
    engine = create_engine(testing, pool_pre_ping=True, hide_parameters=True)
    with engine.connect() as connection:
        assert connection.scalar(text("select current_database()")) == "fittrack_test"
        current_role = connection.scalar(text("select current_user"))
        assert current_role == "fittrack_p09_runner"
        assert connection.scalar(text("select current_setting('cluster_name')")) == "fittrack_p09c_isolated"
        assert connection.scalar(text("select inet_server_port()")) == 55419
        assert not connection.scalar(
            text("select rolsuper from pg_roles where rolname = current_user")
        )
        assert connection.scalar(
            text("select pg_get_userbyid(datdba) from pg_database where datname = current_database()")
        ) == current_role
    fresh_database = not inspect(engine).get_table_names()
    config = Config("alembic.ini")
    config.attributes["database_url"] = settings.test_database_url.get_secret_value()
    command.upgrade(config, "head")
    if fresh_database:
        # Solo la tabla creada por esta fixture puede retirarse aquí.
        command.downgrade(config, "d603direct02")
        command.upgrade(config, "head")
    yield settings, engine, fresh_database
    engine.dispose()


def test_migration_roundtrip_on_fresh_isolated_database(database):
    _, engine, fresh_database = database
    if not fresh_database:
        pytest.skip("La base de pruebas ya contenía tablas; no se ejecuta downgrade destructivo")
    with engine.connect() as connection:
        assert connection.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"


@pytest.fixture
def api(database, monkeypatch):
    global _factory, _test_settings
    settings, engine, _ = database
    ids: list[UUID] = []
    factory = sessionmaker(bind=engine, expire_on_commit=False)
    _factory, _test_settings = factory, settings
    issued.clear()

    def test_db():
        with factory() as session:
            yield session

    monkeypatch.setattr('app.auth.registration_limit._login_limiter', RegistrationLimiter(per_peer=60))
    app.dependency_overrides[get_db] = test_db
    app.dependency_overrides[get_settings] = lambda: settings
    try:
        with TestClient(app) as client:
            yield client, ids, engine
    finally:
        app.dependency_overrides.clear()
        with factory() as session:
            from app.admin.model import SportAuthorization
            from sqlalchemy import delete

            session.execute(delete(SportAuthorization).where(SportAuthorization.user_id.in_(ids)))
            for item_id in issued:
                item = session.get(GymInvitation, item_id)
                if item is not None:
                    session.delete(item)
            session.flush()
            from app.coaching.model import TrainerCapacity
            session.execute(delete(TrainerCapacity).where(TrainerCapacity.trainer_id.in_(ids)))
            for user_id in ids:
                user = session.get(User, user_id)
                if user is not None:
                    session.delete(user)
            session.commit()


issued = []


def payload(username: str, email: str, role: str = "ATHLETE", name: str = "Nombre de prueba"):
    return dict(name=name, username=username, email=email, password=PASSWORD, role=role)


def register(client: TestClient, ids: list[UUID], data: dict) -> dict:
    """Create a historical fixture directly, then authenticate over the production Login route."""
    with _factory() as db, db.begin():
        user, invitation = historical_account(db, data["role"], **{k: data[k] for k in ("name", "username", "email", "password")})
        ids.append(user.id)
        issued.append(invitation.id)
    response = client.post("/api/v1/auth/login", json={"email": data["email"], "password": data["password"]})
    assert response.status_code == 200, response.json()
    assert response.json()["token_type"] == "bearer"
    assert response.json()["expires_in"] == 86400
    assert "password_hash" not in response.text
    return response.json()


@pytest.mark.parametrize("state", ["pending", "expired", "revoked", "consumed"])
def test_historical_invitation_cannot_create_or_consume_after_cut(api, state):
    client, ids, engine = api
    with _factory() as db, db.begin():
        owner = None
        if state == "consumed":
            suffix = uuid4().hex[:10]
            owner, evidence = historical_account(db, "ATHLETE", name="Histórico", username=suffix,
                                                email=f"{suffix}@example.com", password=PASSWORD)
            ids.append(owner.id)
            issued.append(evidence.id)
        invitation, code = historical_invitation(db, "ATHLETE", user=owner, state=state)
        issued.append(invitation.id)
        before = (invitation.code_hash, invitation.consumed_at, invitation.consumed_by, invitation.revoked_at)
    with engine.connect() as db:
        snapshot = db.execute(text("""
            SELECT (SELECT count(*) FROM users), (SELECT count(*) FROM gym_invitations),
                   (SELECT count(*) FROM sport_authorizations), (SELECT count(*) FROM activation_tokens),
                   (SELECT count(*) FROM activation_email_attempts), (SELECT last_value FROM p09_athlete_folio_seq)
        """)).one()
    account = dict(name="Sintético", username="blocked", email="blocked@example.com", password=PASSWORD,
                   password_confirmation=PASSWORD, invitation_code=code)
    with ThreadPoolExecutor(max_workers=2) as pool:
        results = list(pool.map(lambda data: client.post("/api/v1/auth/register", json=data), [account, account | {"role": "ADMIN"}]))
    for response in results:
        assert response.status_code == 410
        assert response.json()["error"]["code"] == "FEATURE_RETIRED"
        assert "access_token" not in response.json()
    with Session(engine) as db:
        item = db.get(GymInvitation, invitation.id)
        assert (item.code_hash, item.consumed_at, item.consumed_by, item.revoked_at) == before
        assert db.execute(text("""
            SELECT (SELECT count(*) FROM users), (SELECT count(*) FROM gym_invitations),
                   (SELECT count(*) FROM sport_authorizations), (SELECT count(*) FROM activation_tokens),
                   (SELECT count(*) FROM activation_email_attempts), (SELECT last_value FROM p09_athlete_folio_seq)
        """)).one() == snapshot


def test_private_cli_reports_retired_without_db(monkeypatch, capsys):
    from app import gym_admin
    monkeypatch.setattr(gym_admin, "create_engine", lambda *_a, **_kw: pytest.fail("Invite must not open DB"))
    monkeypatch.setattr("sys.argv", ["gym_admin", "invite", "--role", "ATHLETE"])
    with pytest.raises(SystemExit) as exit_:
        gym_admin.main()
    assert exit_.value.code == 1
    assert "FEATURE_RETIRED" in capsys.readouterr().err


def test_historical_accounts_of_both_roles_can_login(api):
    client, ids, engine = api
    suffix = uuid4().hex[:10]
    athlete = register(client, ids, payload("athlete_" + suffix, "a" + suffix + "@example.com"))
    trainer = register(
        client, ids, payload("trainer_" + suffix, "t" + suffix + "@example.com", "TRAINER")
    )
    assert athlete["user"]["name"] == trainer["user"]["name"]
    assert athlete["user"]["role"] == "ATHLETE"
    assert trainer["user"]["role"] == "TRAINER"
    with Session(engine) as session:
        user = session.get(User, UUID(athlete["user"]["id"]))
        assert user is not None
        assert user.password_hash.startswith("$argon2id$")
        assert user.password_hash != PASSWORD
        assert user.created_at.tzinfo is not None


def test_login_and_me_use_persisted_identity(api):
    client, ids, engine = api
    suffix = uuid4().hex[:10]
    user = register(client, ids, payload("trainer_" + suffix, "t" + suffix + "@example.com", "TRAINER"))
    login = client.post(
        "/api/v1/auth/login",
        json={"email": ("T" + suffix + "@EXAMPLE.COM").upper(), "password": PASSWORD},
    )
    assert login.status_code == 200
    assert login.json()["expires_in"] == 86400
    assert login.json()["user"]["id"] == user["user"]["id"]
    assert "password_hash" not in login.text
    me = client.get("/api/v1/users/me", headers={"Authorization": "Bearer " + login.json()["access_token"]})
    assert me.status_code == 200
    assert me.json()["role"] == "TRAINER"
    assert me.json()["id"] == user["user"]["id"]
    import jwt

    with Session(engine) as session:
        record = session.get(User, UUID(user["user"]["id"]))
        record.name = "Nombre actualizado"
        session.commit()

    # Keep the server-authority assertion without mutating the role/folio pair.
    claims = jwt.decode(login.json()["access_token"], options={"verify_signature": False})
    claims["role"] = "ATHLETE"
    signed_with_stale_role = jwt.encode(claims, _test_settings.jwt_secret_key.get_secret_value(), algorithm="HS256")
    updated = client.get("/api/v1/users/me", headers={"Authorization": "Bearer " + signed_with_stale_role})
    assert updated.status_code == 200
    assert updated.json()["role"] == "TRAINER"
    assert updated.json()["name"] == "Nombre actualizado"


def test_invalid_credentials_and_token_are_generic(api):
    client, ids, _ = api
    suffix = uuid4().hex[:10]
    register(client, ids, payload("athlete_" + suffix, "a" + suffix + "@example.com"))
    bad_password = client.post(
        "/api/v1/auth/login",
        json={"email": "a" + suffix + "@example.com", "password": "wrong"},
    )
    missing_user = client.post(
        "/api/v1/auth/login",
        json={"email": "missing" + suffix + "@example.com", "password": "wrong"},
    )
    assert bad_password.status_code == missing_user.status_code == 401
    assert bad_password.json() == missing_user.json()
    assert bad_password.headers["www-authenticate"] == "Bearer"
    missing_token = client.get("/api/v1/users/me")
    altered = client.get("/api/v1/users/me", headers={"Authorization": "Bearer altered"})
    assert missing_token.status_code == altered.status_code == 401
    assert altered.headers["www-authenticate"] == "Bearer"


def test_database_rejects_invalid_role(api):
    _, _, engine = api
    suffix = uuid4().hex[:10]
    with Session(engine) as session:
        session.add(
            User(
                name="Rol inválido",
                username="bad_" + suffix,
                email="bad" + suffix + "@example.com",
                password_hash="test-only",
                role="OWNER",
            )
        )
        with pytest.raises(IntegrityError):
            session.commit()
        session.rollback()


def test_migration_is_at_head(api):
    _, _, engine = api
    with engine.connect() as connection:
        assert connection.scalar(text("select version_num from alembic_version")) == "p10b1_exercises"


def test_role_dependency_rejects_other_role(api):
    _, ids, engine = api
    suffix = uuid4().hex[:10]
    with Session(engine) as session:
        user = User(
            name="Prueba", username="role_" + suffix,
            email="role" + suffix + "@example.com",
            password_hash="test-only", role="TRAINER",
        )
        session.add(user)
        session.commit()
        ids.append(user.id)
        dependency = require_roles(UserRole.ATHLETE)
        with pytest.raises(ApiError) as error:
            dependency(user)
        assert error.value.status_code == 403
        assert require_roles(UserRole.TRAINER)(user) is user


def test_deactivated_user_cannot_login_or_use_old_jwt(api):
    client, ids, _ = api
    suffix = uuid4().hex[:10]
    data = payload("inactive_" + suffix, suffix + "@example.com")
    body = register(client, ids, data)
    with _factory() as db:
        apply_deactivation(db, db.get(User, UUID(body["user"]["id"])))
        db.commit()
    assert client.post("/api/v1/auth/login", json={"email": data["email"], "password": PASSWORD}).status_code == 401
    assert client.get("/api/v1/users/me", headers={"Authorization": "Bearer " + body["access_token"]}).status_code == 401


def test_incremental_migration_preserves_existing_users(database):
    from sqlalchemy import select
    _, engine, _ = database
    schema = "migration_" + uuid4().hex
    with engine.connect() as connection:
        tx = connection.begin()
        try:
            connection.execute(text('CREATE SCHEMA "' + schema + '"'))
            connection.execute(text('SET LOCAL search_path TO "' + schema + '"'))
            config = Config("alembic.ini")
            config.attributes["connection"] = connection
            command.upgrade(config, "bd7cce2c8602")
            user_id = uuid4()
            connection.execute(text("INSERT INTO users (id,username,name,email,password_hash,role,created_at,updated_at) VALUES (:id,'legacy','Legacy','legacy@example.com','test-only','ATHLETE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)"), {"id": user_id})
            command.upgrade(config, "h608push01")
            row = connection.execute(text("SELECT id, is_active FROM users")).one()
            assert row.id == user_id and row.is_active is True
            with pytest.raises(RuntimeError, match="Downgrade bloqueado"):
                command.downgrade(config, "bd7cce2c8602")
            assert connection.scalar(text("SELECT count(*) FROM users")) == 1
            command.upgrade(config, "head")
            assert connection.scalar(text("SELECT is_active FROM users WHERE id=:id"), {"id": user_id}) is True
            with pytest.raises(RuntimeError, match="would lose administrative data or assigned folios"):
                command.downgrade(config, "h608push01")
            assert connection.scalar(text("SELECT folio FROM users WHERE id=:id"), {"id": user_id}) == "MEM-0001"
        finally:
            tx.rollback()
