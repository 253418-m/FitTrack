from datetime import datetime, timezone
from enum import StrEnum
from uuid import UUID, uuid4

from sqlalchemy import (
    Boolean, CheckConstraint, DateTime, FetchedValue, Index, Integer, String,
    UniqueConstraint, Uuid, text,
)
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base


class UserRole(StrEnum):
    ATHLETE = "ATHLETE"
    TRAINER = "TRAINER"
    ADMIN = "ADMIN"


class AccountStatus(StrEnum):
    PENDING_ACTIVATION = "PENDING_ACTIVATION"
    ACTIVE = "ACTIVE"
    INACTIVE = "INACTIVE"


def utc_now() -> datetime:
    return datetime.now(timezone.utc)


class User(Base):
    __tablename__ = "users"
    __table_args__ = (
        CheckConstraint("role IN ('ATHLETE', 'TRAINER', 'ADMIN')", name="ck_users_role"),
        CheckConstraint(
            "account_status IN ('PENDING_ACTIVATION', 'ACTIVE', 'INACTIVE')",
            name="ck_users_account_status",
        ),
        CheckConstraint(
            "is_active = (account_status = 'ACTIVE')", name="ck_users_status_compat"
        ),
        CheckConstraint("session_version >= 0", name="ck_users_session_version"),
        CheckConstraint(
            "(username IS NULL) = (password_hash IS NULL) "
            "AND (account_status <> 'ACTIVE' OR username IS NOT NULL) "
            "AND (account_status <> 'PENDING_ACTIVATION' OR username IS NULL) "
            "AND (role <> 'ADMIN' OR username IS NOT NULL) "
            "AND (password_hash IS NULL OR length(btrim(password_hash)) > 0)",
            name="ck_users_credentials",
        ),
        CheckConstraint(
            "email = lower(btrim(email)) AND length(email) > 0 "
            "AND (username IS NULL OR username ~ '^[a-z0-9._]{3,30}$')",
            name="ck_users_normalized_identity",
        ),
        CheckConstraint(
            "(role = 'ADMIN' AND folio IS NULL) OR "
            "(role = 'ATHLETE' AND folio IS NOT NULL AND folio ~ '^MEM-[0-9]{4,}$') OR "
            "(role = 'TRAINER' AND folio IS NOT NULL AND folio ~ '^CON-[0-9]{4,}$')",
            name="ck_users_folio",
        ),
        UniqueConstraint("folio", name="uq_users_folio"),
        UniqueConstraint("id", "role", name="uq_users_id_role"),
        Index("uq_users_single_admin", "role", unique=True, postgresql_where=text("role = 'ADMIN'")),
        Index("ix_users_role_account_status", "role", "account_status"),
    )

    id: Mapped[UUID] = mapped_column(Uuid(as_uuid=True), primary_key=True, default=uuid4)
    username: Mapped[str | None] = mapped_column(String(30), unique=True)
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    email: Mapped[str] = mapped_column(String(254), unique=True, nullable=False)
    password_hash: Mapped[str | None] = mapped_column(String(255))
    role: Mapped[str] = mapped_column(String(7), nullable=False)
    # The PostgreSQL trigger mirrors account_status and accepts legacy boolean writers.
    is_active: Mapped[bool] = mapped_column(Boolean, server_default=FetchedValue(), server_onupdate=FetchedValue())
    account_status: Mapped[str] = mapped_column(
        String(18), server_default=FetchedValue(), server_onupdate=FetchedValue()
    )
    session_version: Mapped[int] = mapped_column(Integer, server_default=text("0"))
    folio: Mapped[str | None] = mapped_column(String(24), server_default=FetchedValue())
    created_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utc_now
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime(timezone=True), nullable=False, default=utc_now, onupdate=utc_now
    )
