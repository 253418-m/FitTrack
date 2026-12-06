from collections.abc import Iterator
from functools import lru_cache

from sqlalchemy import Connection, Engine, create_engine, text
from sqlalchemy.engine import make_url
from sqlalchemy.orm import Session, sessionmaker

from app.core.config import Settings, get_settings

ISOLATED_DATABASES = {"fittrack_p09_test", "fittrack_p09_empty", "fittrack_p09_restore", "fittrack_test"}


def isolated_url(settings: Settings):
    url = make_url(settings.database_url.get_secret_value())
    if (
        not settings.p09_isolated or settings.app_env != "test" or settings.fcm_enabled
        or url.drivername != "postgresql+psycopg" or url.host != "127.0.0.1"
        or url.port != 55419 or url.database not in ISOLATED_DATABASES
        or url.username != "fittrack_p09_runner" or url.query
    ):
        raise RuntimeError("P09 solo admite el clúster PostgreSQL aislado con FCM deshabilitado.")
    return url


def verify_isolation(connection: Connection, database: str) -> None:
    identity = connection.execute(text("""
        SELECT current_database(), current_user, host(inet_server_addr()), inet_server_port(),
               current_setting('cluster_name'), pg_get_userbyid(datdba) = current_user,
               rolsuper OR rolcreatedb OR rolcreaterole OR rolreplication OR rolbypassrls
        FROM pg_roles, pg_database WHERE rolname = current_user AND datname = current_database()
    """)).one()
    if identity != (database, "fittrack_p09_runner", "127.0.0.1", 55419, "fittrack_p09c_isolated", True, False):
        raise RuntimeError("Identidad inesperada del clúster PostgreSQL de P09.")
    if connection.scalar(text("SELECT version_num FROM alembic_version")) != "p10b1_exercises":
        raise RuntimeError("P09 requiere la revisión p10b1_exercises.")


@lru_cache
def get_engine() -> Engine:
    url = isolated_url(get_settings())
    engine = create_engine(url, pool_pre_ping=True, hide_parameters=True,
                           connect_args={"options": "-csearch_path=public"})
    try:
        with engine.connect() as connection:
            verify_isolation(connection, url.database)
    except Exception:
        engine.dispose()
        raise
    return engine


def get_db() -> Iterator[Session]:
    with sessionmaker(bind=get_engine(), expire_on_commit=False)() as session:
        yield session
