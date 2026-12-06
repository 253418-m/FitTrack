from alembic import context
from sqlalchemy import create_engine, pool

from app.admin import model as admin_model
from app.contact import model as contact_model
from app.push import model as push_model
from app.core.config import get_settings
from app.db.base import Base
from app.db.session import database_url, verify_isolated_identity
from app.habits import model as habits_model
from app.routines import model as routines_model
from app.coaching import model as coaching_model
from app.coaching import reviews as reviews_model
from app.invitations import model as invitation_model
from app.users import model  # Register model metadata

config = context.config
target_metadata = Base.metadata


def get_url() -> str:
    supplied_url = config.attributes.get("database_url")
    return supplied_url or database_url(get_settings())


def run_migrations_offline() -> None:
    context.configure(
        url=get_url(),
        target_metadata=target_metadata,
        literal_binds=True,
        dialect_opts={"paramstyle": "named"},
        compare_type=True,
    )
    with context.begin_transaction():
        context.run_migrations()


def run_migrations_online() -> None:
    supplied = config.attributes.get('connection')
    if supplied is not None:
        context.configure(connection=supplied, target_metadata=target_metadata, compare_type=True)
        with context.begin_transaction():
            context.run_migrations()
        return
    settings = None if config.attributes.get("database_url") else get_settings()
    url = get_url()
    engine = create_engine(url, poolclass=pool.NullPool, hide_parameters=True,
                           connect_args={"options": "-csearch_path=public"})
    try:
        with engine.connect() as connection:
            if settings is not None and settings.p09_isolated:
                verify_isolated_identity(connection, url.database)
                connection.rollback()
            context.configure(connection=connection, target_metadata=target_metadata, compare_type=True)
            with context.begin_transaction():
                context.run_migrations()
    finally:
        engine.dispose()


if context.is_offline_mode():
    run_migrations_offline()
else:
    run_migrations_online()
