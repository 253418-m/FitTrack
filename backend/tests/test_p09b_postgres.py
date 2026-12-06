"""PostgreSQL-only P09.B checks. Test databases must be dedicated, local, and owned by the runner."""

from concurrent.futures import ThreadPoolExecutor
from datetime import date, datetime, timedelta, timezone
from hashlib import sha256
import os
from pathlib import Path
import subprocess
from threading import Barrier
from uuid import UUID, uuid4

import pytest
from alembic import command
from alembic.config import Config
from sqlalchemy import MetaData, create_engine, select, text
from sqlalchemy.engine import make_url
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.admin.model import ActivationEmailAttempt, ActivationToken, AdminOperation, SportAuthorization
from app.admin.repository import authorized_sport_member, find_operation_receipt, lock_available_sport_slot, replace_activation_digest, sport_capacity
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.model import GymInvitation
from app.users.model import User, UserRole

BASE = "h608push01"
HEAD = "p10b1_exercises"
NOW = datetime(2026, 1, 1, tzinfo=timezone.utc)


def guarded_url(variable, name):
    value = os.environ.get(variable)
    if not value:
        pytest.skip(f"Set {variable} to a dedicated PostgreSQL database")
    url = make_url(value)
    assert url.drivername == "postgresql+psycopg"
    assert url.host in ("127.0.0.1", "::1") and url.port
    assert url.database == name
    assert not url.query
    with create_engine(url, hide_parameters=True).connect() as db:
        identity = db.execute(text("""
            SELECT current_database(), inet_server_port(), current_user,
                   pg_get_userbyid(datdba), rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls
            FROM pg_roles, pg_database WHERE rolname = current_user AND datname = current_database()
        """)).one()
        assert identity == (name, url.port, url.username, url.username, False)
    return url


def migration(engine, action, revision=None):
    with engine.connect() as db:
        config = Config("alembic.ini")
        config.attributes["connection"] = db
        if revision is None:
            action(config)
        else:
            action(config, revision)


@pytest.fixture
def sandbox():
    url = guarded_url("FITTRACK_P09_DATABASE_URL", "fittrack_p09_test")
    schema = f"p09_{uuid4().hex}"
    with create_engine(url, hide_parameters=True).begin() as db:
        db.execute(text(f"CREATE SCHEMA {schema}"))
    engine = create_engine(url, connect_args={"options": f"-csearch_path={schema}"}, hide_parameters=True)
    try:
        yield engine, url, schema
    finally:
        engine.dispose()


@pytest.fixture
def upgraded(sandbox):
    engine, _, _ = sandbox
    migration(engine, command.upgrade, HEAD)
    return engine


def new_user(db, role="ATHLETE", status="ACTIVE", *, identity=None):
    suffix = uuid4().hex[:12]
    username = f"qa_{suffix}" if status == "ACTIVE" else None
    if identity:
        username = identity
    row = User(
        role=role, account_status=status, name="Persona sintetica",
        email=f"{suffix}@example.com", username=username,
        password_hash="fixture-only" if username else None,
    )
    db.add(row)
    db.flush()
    return row


def insert_legacy(engine, *, invalid=False):
    meta = MetaData()
    meta.reflect(engine)
    ids = [UUID(int=i) for i in range(1, 8)]
    athlete, trainer, legacy, inactive, mismatch, revoked, expired = ids
    with engine.begin() as db:
        def add(table, **values):
            db.execute(meta.tables[table].insert().values(**values))

        for index, user_id in enumerate(ids, 1):
            add(
                "users", id=user_id, role="TRAINER" if user_id == trainer else "ATHLETE",
                is_active=user_id != inactive, username=f"synthetic_{index}", name="Persona sintetica",
                email=f"synthetic_{index}@example.com" if not invalid or index != 1 else "INVALID@example.com",
                password_hash="fixture-only", created_at=NOW, updated_at=NOW,
            )
        for index, (role, consumer, revocation, expiry) in enumerate([
            ("ATHLETE", athlete, None, NOW + timedelta(hours=1)),
            ("TRAINER", trainer, None, NOW + timedelta(hours=1)),
            ("ATHLETE", inactive, None, NOW + timedelta(hours=1)),
            ("TRAINER", mismatch, None, NOW + timedelta(hours=1)),
            ("ATHLETE", None, NOW, NOW + timedelta(hours=1)),
            ("ATHLETE", None, None, NOW - timedelta(hours=1)),
            ("ATHLETE", None, None, NOW + timedelta(days=3650)),
            ("ATHLETE", athlete, None, NOW + timedelta(hours=2)),
        ]):
            add(
                "gym_invitations", id=uuid4(), role=role, consumed_by=consumer,
                code_hash=sha256(f"synthetic-{index}".encode()).hexdigest(),
                created_at=NOW - timedelta(days=1), expires_at=expiry,
                consumed_at=NOW if consumer else None, revoked_at=revocation,
            )
        add("trainer_capacities", trainer_id=trainer, capacity=8, updated_at=NOW)
        link = uuid4()
        historical = uuid4()
        add("trainer_athletes", id=link, athlete_id=athlete, trainer_id=trainer, started_at=NOW)
        add(
            "trainer_athletes", id=historical, athlete_id=inactive, trainer_id=trainer,
            started_at=NOW, ended_at=NOW, end_reason="ACCOUNT_DEACTIVATED",
        )
        add("coaching_audit", id=uuid4(), relationship_id=historical, operator="synthetic", reason="fixture", created_at=NOW)
        add("trainer_requests", id=uuid4(), athlete_id=athlete, trainer_id=trainer, status="ACCEPTED", created_at=NOW, resolved_at=NOW)
        for scheduled, completed in ((date(2026, 1, 1), True), (date(2026, 1, 2), False)):
            routine = uuid4()
            add(
                "routines", id=routine, trainer_athlete_id=link, athlete_id=athlete, scheduled_date=scheduled,
                name="Fixture", muscle_group="General", level="Principiante", duration_min=10, revision=1,
                created_at=NOW, updated_at=NOW,
            )
            add("exercises", id=uuid4(), routine_id=routine, name="Fixture", sets=1, repetitions=8, position=0)
            if completed:
                add("routine_completions", id=uuid4(), routine_id=routine, completed_at=NOW)
        add(
            "daily_habits", id=uuid4(), athlete_id=athlete, habit_date=NOW.date(), water_completed=True,
            sleep_completed=False, stretching_completed=True, steps=8000, revision=1, created_at=NOW, updated_at=NOW,
        )
        add("habit_reset_generations", athlete_id=athlete, habit_date=NOW.date(), generation=1)
        add("trainer_reviews", id=uuid4(), athlete_id=athlete, trainer_id=trainer, rating=4, created_at=NOW, updated_at=NOW)
        add(
            "contact_messages", id=uuid4(), sender_id=athlete, sender_name="Persona sintetica",
            sender_email="synthetic_1@example.com", subject="Fixture", message="Fixture", created_at=NOW,
        )
        add(
            "push_devices", installation_id=uuid4(), user_id=athlete, token="fixture-device", platform="ANDROID",
            generation=uuid4(), created_at=NOW, updated_at=NOW,
        )
    return meta, ids


def fingerprints(engine, meta):
    with engine.connect() as db:
        return {
            table.name: sha256(repr(db.execute(select(table).order_by(*table.primary_key)).all()).encode()).hexdigest()
            for table in meta.tables.values() if table.name != "alembic_version"
        }


def test_historical_upgrade_and_restoration(sandbox, tmp_path):
    engine, url, schema = sandbox
    restore_url = guarded_url("FITTRACK_P09_RESTORE_URL", "fittrack_p09_restore")
    pg_bin = Path(os.environ["FITTRACK_P09_PG_BIN"])
    migration(engine, command.upgrade, BASE)
    meta, ids = insert_legacy(engine)
    before = fingerprints(engine, meta)
    backup = tmp_path / "p09b-h608push01.dump"

    def utility(executable, target, *args):
        env = os.environ.copy()
        env.pop("PGPASSWORD", None)
        if target.password:
            env["PGPASSWORD"] = target.password
        subprocess.run(
            [str(pg_bin / (executable + (".exe" if os.name == "nt" else ""))),
             "--no-password", "-h", target.host, "-p", str(target.port), "-U", target.username,
             *map(str, args)], check=True, env=env, capture_output=True,
        )

    utility("pg_dump", url, "-Fc", "-n", schema, "-f", backup, url.database)
    assert backup.stat().st_size
    utility("pg_restore", restore_url, "--exit-on-error", "--no-owner", "-d", restore_url.database, backup)
    restored = create_engine(restore_url, connect_args={"options": f"-csearch_path={schema}"}, hide_parameters=True)
    try:
        with restored.connect() as db:
            assert db.scalar(text("SELECT version_num FROM alembic_version")) == BASE
        assert fingerprints(restored, meta) == before
        for target in (engine, restored):
            migration(target, command.upgrade, HEAD)
            migration(target, command.check)
            assert fingerprints(target, meta) == before
            with Session(target) as db:
                # The pre-cutover rule is retained only as a baseline for this migration assertion.
                historical = select(GymInvitation.id).where(
                    GymInvitation.consumed_by == User.id, GymInvitation.consumed_at.is_not(None),
                    GymInvitation.revoked_at.is_(None), GymInvitation.role == User.role,
                ).exists()
                old = dict(db.execute(select(User.id, User.is_active.is_(True) & historical)).all())
                new = dict(db.execute(select(User.id, authorized_sport_member())).all())
                assert new == old == {user_id: index in (0, 1) for index, user_id in enumerate(ids)}
                evidence = set(db.scalars(select(SportAuthorization.user_id)))
                assert evidence == {ids[0], ids[1], ids[3]}
                expected_folios = ["MEM-0001", "CON-0001", "MEM-0002", "MEM-0003", "MEM-0004", "MEM-0005", "MEM-0006"]
                assert [db.get(User, user_id).folio for user_id in ids] == expected_folios
                assert not db.scalar(text("""
                    SELECT EXISTS (
                        SELECT 1 FROM pg_constraint
                        WHERE connamespace = current_schema()::regnamespace
                            AND contype = 'f' AND NOT convalidated
                    )
                """))
                assert new_user(db).folio == "MEM-0007"
                assert new_user(db, "TRAINER").folio == "CON-0002"
        with Session(engine) as db, db.begin():
            new_user(db, "ADMIN")
            new_user(db, status="PENDING_ACTIVATION")
        with pytest.raises(RuntimeError, match="would lose"):
            migration(engine, command.downgrade, BASE)
        with engine.connect() as db:
            assert db.scalar(text("SELECT version_num FROM alembic_version")) == HEAD
        assert {table: value for table, value in fingerprints(engine, meta).items() if table != "users"} == {
            table: value for table, value in before.items() if table != "users"
        }
        print(f"Respaldo aislado verificado: {backup}")
    finally:
        restored.dispose()


def test_preflight_refuses_noncanonical_identity(sandbox):
    engine, _, _ = sandbox
    migration(engine, command.upgrade, BASE)
    meta, _ = insert_legacy(engine, invalid=True)
    before = fingerprints(engine, meta)
    with pytest.raises(RuntimeError, match="incompatible legacy identity"):
        migration(engine, command.upgrade, HEAD)
    assert fingerprints(engine, meta) == before
    with engine.connect() as db:
        assert db.scalar(text("SELECT version_num FROM alembic_version")) == BASE


def concurrent(engine, work):
    ready = Barrier(2)

    def attempt(index):
        try:
            with Session(engine) as db, db.begin():
                ready.wait(timeout=8)
                return work(db, index)
        except IntegrityError as exc:
            return exc.orig.diag.constraint_name
        except ApiError as exc:
            return exc.code

    with ThreadPoolExecutor(max_workers=2) as pool:
        return list(pool.map(attempt, range(2)))


def test_admin_singleton_including_inactive(upgraded):
    outcomes = concurrent(upgraded, lambda db, i: new_user(db, "ADMIN").role)
    assert sorted(outcomes) == ["ADMIN", "uq_users_single_admin"]
    with Session(upgraded) as db, db.begin():
        admin = db.scalar(select(User))
        assert admin.folio is None
        admin.is_active = False
    with Session(upgraded) as db, db.begin():
        assert db.scalar(select(User.account_status)) == "INACTIVE"
        with pytest.raises(IntegrityError), db.begin_nested():
            new_user(db, "ADMIN")


def test_account_checks_and_legacy_boolean(upgraded):
    with Session(upgraded) as db, db.begin():
        pending = new_user(db, status="PENDING_ACTIVATION")
        active = new_user(db)
        inactive = new_user(db, status="INACTIVE", identity="inactive_fixture")
        no_credentials = new_user(db, status="INACTIVE")
        assert [user.is_active for user in (pending, active, inactive, no_credentials)] == [False, True, False, False]
        for sql, constraint in [
            ("account_status='INVALID'", "ck_users_account_status"),
            ("username='partial'", "ck_users_credentials"),
            ("session_version=-1", "ck_users_session_version"),
            ("is_active=true", "ck_users_credentials"),
        ]:
            with pytest.raises(IntegrityError) as raised, db.begin_nested():
                db.execute(text(f"UPDATE users SET {sql} WHERE id=:id"), {"id": pending.id})
            assert raised.value.orig.diag.constraint_name == constraint
        with pytest.raises(IntegrityError), db.begin_nested():
            db.execute(text("UPDATE users SET is_active=true, account_status='INACTIVE' WHERE id=:id"), {"id": pending.id})
        active.is_active = False
        db.flush()
        db.refresh(active)
        assert active.account_status == "INACTIVE"


def test_folios_concurrent_overflow_and_rollback(upgraded):
    assert sorted(concurrent(upgraded, lambda db, i: new_user(db).folio)) == ["MEM-0001", "MEM-0002"]
    with Session(upgraded) as db:
        assert new_user(db).folio == "MEM-0003"
        db.rollback()
    with Session(upgraded) as db, db.begin():
        assert new_user(db).folio == "MEM-0004"
        assert new_user(db, "TRAINER").folio == "CON-0001"
        db.execute(text("SELECT setval('p09_athlete_folio_seq', 9999)"))
        assert new_user(db).folio == "MEM-10000"


def test_membership_rejects_wrong_role_and_admin(upgraded):
    with Session(upgraded) as db, db.begin():
        admin = new_user(db, "ADMIN")
        athlete = new_user(db)
        for user, role in ((admin, "ATHLETE"), (athlete, "TRAINER"), (admin, "ADMIN")):
            with pytest.raises(IntegrityError), db.begin_nested():
                db.add(SportAuthorization(
                    user_id=user.id, role=role, origin="ADMIN_REGISTRATION", admin_id=admin.id
                ))
                db.flush()
        with pytest.raises(IntegrityError), db.begin_nested():
            db.add(SportAuthorization(user_id=athlete.id, role="ATHLETE", origin="ADMIN_REGISTRATION", admin_id=athlete.id))
            db.flush()
        db.add(SportAuthorization(user_id=athlete.id, role="ATHLETE", origin="ADMIN_REGISTRATION", admin_id=admin.id))
        db.flush()
        assert set(db.scalars(select(User.id).where(authorized_sport_member()))) == {athlete.id}


def insert_digest(db, owner, digest, **overrides):
    fields = dict(
        user_id=owner, purpose="ACCOUNT_ACTIVATION", digest=digest, issued_at=NOW, expires_at=NOW + timedelta(hours=24)
    )
    fields.update(overrides)
    token = ActivationToken(**fields)
    db.add(token)
    db.flush()
    return token


def test_token_checks_and_expired_replacement(upgraded):
    with Session(upgraded) as db, db.begin():
        owner = new_user(db, status="PENDING_ACTIVATION")
        other = new_user(db, status="PENDING_ACTIVATION")
        expired = insert_digest(db, owner.id, "1" * 64)
        for user_id, digest, overrides, constraint in [
            (other.id, "1" * 64, {}, "uq_activation_tokens_digest"),
            (owner.id, "2" * 64, {}, "uq_activation_tokens_unclosed"),
            (other.id, "2" * 64, {"expires_at": NOW}, "ck_activation_tokens_dates"),
            (other.id, "2" * 64, {"consumed_at": NOW, "revoked_at": NOW}, "ck_activation_tokens_dates"),
            (other.id, "2" * 64, {"consumed_at": NOW - timedelta(seconds=1)}, "ck_activation_tokens_dates"),
            (other.id, "2" * 64, {"consumed_at": NOW + timedelta(hours=24)}, "ck_activation_tokens_dates"),
            (other.id, "2" * 64, {"purpose": "LOGIN"}, "ck_activation_tokens_purpose"),
            (other.id, "raw-token", {}, "ck_activation_tokens_digest"),
        ]:
            with pytest.raises(IntegrityError) as raised, db.begin_nested():
                insert_digest(db, user_id, digest, **overrides)
            assert raised.value.orig.diag.constraint_name == constraint
        admin = new_user(db, "ADMIN")
        with pytest.raises(IntegrityError), db.begin_nested():
            insert_digest(db, admin.id, "3" * 64)
        attempt = replace_activation_digest(db, owner.id, "3" * 64)
        db.refresh(expired)
        replacement = db.get(ActivationToken, attempt.token_id)
        assert expired.revoked_at == replacement.issued_at
        assert replacement.expires_at - replacement.issued_at == timedelta(hours=24)
        assert attempt.status == "PENDING"
        with pytest.raises(IntegrityError), db.begin_nested():
            db.add(ActivationEmailAttempt(token_id=replacement.id))
            db.flush()


def test_unclosed_tokens_conflict_concurrently(upgraded):
    with Session(upgraded) as db, db.begin():
        owner = new_user(db, status="PENDING_ACTIVATION").id
    outcomes = concurrent(upgraded, lambda db, i: insert_digest(db, owner, str(i) * 64).purpose)
    assert sorted(outcomes) == ["ACCOUNT_ACTIVATION", "uq_activation_tokens_unclosed"]


def test_last_sport_slot_and_conversion(upgraded):
    settings = Settings(
        database_url="postgresql+psycopg://unused@127.0.0.1/unused", jwt_secret_key="0" * 32,
        gym_athlete_limit=2, gym_trainer_limit=1,
    )
    with Session(upgraded) as db, db.begin():
        new_user(db)
        new_user(db, status="INACTIVE")
        new_user(db, "ADMIN")
        now = db.scalar(text("SELECT clock_timestamp()"))
        invitation = GymInvitation(
            role="ATHLETE", code_hash="a" * 64, created_at=now,
            expires_at=now + timedelta(hours=1),
        )
        db.add(invitation)
        db.flush()
        lock_available_sport_slot(db, UserRole.ATHLETE, settings)
        assert sport_capacity(db, UserRole.ATHLETE, settings)["available"] == 1
        assert invitation.revoked_at is None and invitation.consumed_at is None

    def reserve(db, _):
        lock_available_sport_slot(db, UserRole.ATHLETE, settings)
        return new_user(db, status="PENDING_ACTIVATION").account_status

    assert sorted(concurrent(upgraded, reserve)) == ["GYM_CAPACITY_REACHED", "PENDING_ACTIVATION"]
    with Session(upgraded) as db, db.begin():
        assert sport_capacity(db, UserRole.ATHLETE, settings)["reserved"] == 1
        assert sport_capacity(db, UserRole.TRAINER, settings)["available"] == 1
        lock_settings = settings.model_copy(update={"gym_athlete_limit": 1})
        with pytest.raises(ApiError):
            lock_available_sport_slot(db, UserRole.ATHLETE, lock_settings)
        pending = db.scalar(select(User).where(User.account_status == "PENDING_ACTIVATION"))
        insert_digest(db, pending.id, "5" * 64)
        assert sport_capacity(db, UserRole.ATHLETE, lock_settings)["reserved"] == 1
        pending.username, pending.password_hash, pending.account_status = "converted", "fixture-only", "ACTIVE"
        db.flush()
        assert sport_capacity(db, UserRole.ATHLETE, lock_settings) == {
            "limit": 1, "active": 2, "reserved": 0, "available": 0,
        }


def test_audit_history_and_idempotency(upgraded):
    with Session(upgraded) as db, db.begin():
        admin = new_user(db, "ADMIN")
        owner = new_user(db, status="PENDING_ACTIVATION")
        key = uuid4()
        fields = dict(
            admin_id=admin.id, target_user_id=owner.id, action="REGISTER", idempotency_key=key,
            request_fingerprint="a" * 64, result_code="USER_CREATED", result_status="PENDING_ACTIVATION",
        )
        first = AdminOperation(**fields)
        db.add(first)
        db.flush()
        assert find_operation_receipt(db, admin.id, "REGISTER", key, "a" * 64).id == first.id
        with pytest.raises(ApiError) as conflict:
            find_operation_receipt(db, admin.id, "REGISTER", key, "b" * 64)
        assert conflict.value.code == "IDEMPOTENCY_CONFLICT"
        with pytest.raises(IntegrityError), db.begin_nested():
            db.add(AdminOperation(**fields))
            db.flush()
        with pytest.raises(IntegrityError), db.begin_nested():
            db.add(AdminOperation(**{**fields, "action": "DEACTIVATE"}))
            db.flush()
        with pytest.raises(IntegrityError), db.begin_nested():
            db.add(AdminOperation(**{**fields, "action": "DEACTIVATE", "reason": "fixture"}))
            db.flush()
        db.add(AdminOperation(**{**fields, "action": "DEACTIVATE", "reason": "fixture", "result_status": "INACTIVE"}))
        owner.account_status = "INACTIVE"
        db.flush()
        assert first.result_status == "PENDING_ACTIVATION"
