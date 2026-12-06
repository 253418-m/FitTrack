from collections.abc import Iterator
from functools import lru_cache

from sqlalchemy import Connection, Engine, create_engine, text
from sqlalchemy.engine import URL, make_url
from sqlalchemy.orm import Session, sessionmaker

from app.core.config import Settings, get_settings

ISOLATED_DATABASES = {"fittrack_p09_test", "fittrack_p09_empty", "fittrack_p09_restore", "fittrack_test"}


def isolated_url(settings: Settings) -> URL:
    url = make_url(settings.database_url.get_secret_value())
    if (
        not settings.p09_isolated or settings.app_env != "test" or settings.fcm_enabled
        or url.drivername != "postgresql+psycopg" or url.host != "127.0.0.1"
        or url.port != 55419 or url.database not in ISOLATED_DATABASES
        or url.username != "fittrack_p09_runner" or url.query
    ):
        raise RuntimeError("P09 solo admite el clúster PostgreSQL aislado con FCM deshabilitado.")
    return url


def database_url(settings: Settings) -> URL:
    if settings.p09_isolated:
        return isolated_url(settings)
    url = make_url(settings.database_url.get_secret_value())
    if (
        not url.host or not url.username or not url.database
        or url.username == "fittrack_p09_runner" or url.database.startswith("fittrack_p09_")
        or url.port == 55419
        or url.query.keys() - {"sslmode", "sslrootcert", "sslcert", "sslkey", "connect_timeout"}
    ):
        raise RuntimeError("DATABASE_URL operativa ambigua o reservada para P09.")
    if settings.app_env == "production" and url.query.get("sslmode") != "verify-full":
        raise RuntimeError("PostgreSQL de producción requiere sslmode=verify-full.")
    return url


def verify_isolated_identity(connection: Connection, database: str) -> None:
    identity = connection.execute(text("""
        SELECT current_database(), current_user, host(inet_server_addr()), inet_server_port(),
               current_setting('cluster_name'), pg_get_userbyid(datdba) = current_user,
               rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls
        FROM pg_roles, pg_database WHERE rolname = current_user AND datname = current_database()
    """)).one()
    if identity != (database, "fittrack_p09_runner", "127.0.0.1", 55419, "fittrack_p09c_isolated", True, False):
        raise RuntimeError("Identidad inesperada del clúster PostgreSQL de P09.")


def verify_schema(connection: Connection) -> None:
    revisions = connection.scalars(text("SELECT version_num FROM public.alembic_version")).all()
    if revisions != ["p10b1_exercises"]:
        raise RuntimeError("FitTrack requiere la revisión p10b1_exercises.")


def open_engine(settings: Settings) -> Engine:
    url = database_url(settings)
    engine = create_engine(url, pool_pre_ping=True, hide_parameters=True,
                           connect_args={"options": "-csearch_path=public"})
    try:
        with engine.connect() as connection:
            if settings.p09_isolated:
                verify_isolated_identity(connection, url.database)
            verify_schema(connection)
    except Exception:
        engine.dispose()
        raise
    return engine


@lru_cache
def get_engine() -> Engine:
    return open_engine(get_settings())


def get_db() -> Iterator[Session]:
    with sessionmaker(bind=get_engine(), expire_on_commit=False)() as session:
        yield session
