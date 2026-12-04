"""Persistence for administrative accounts. The HTTP layer is introduced separately."""

from datetime import datetime
from uuid import UUID, uuid4

from sqlalchemy import CheckConstraint, DateTime, ForeignKey, ForeignKeyConstraint, Index, String, UniqueConstraint, Uuid, text
from sqlalchemy.orm import Mapped, mapped_column

from app.db.base import Base
from app.users.model import utc_now


class SportAuthorization(Base):
    __tablename__ = "sport_authorizations"
    __table_args__ = (
        ForeignKeyConstraint(
            ["user_id", "role"], ["users.id", "users.role"],
            name="fk_sport_authorizations_user_role", ondelete="RESTRICT",
        ),
        CheckConstraint("role IN ('ATHLETE', 'TRAINER')", name="ck_sport_authorizations_role"),
        CheckConstraint(
            "(origin = 'LEGACY_INVITATION' AND invitation_id IS NOT NULL "
            "AND admin_id IS NULL AND operator_ref IS NULL AND reason IS NULL) OR "
            "(origin = 'ADMIN_REGISTRATION' AND invitation_id IS NULL "
            "AND admin_id IS NOT NULL AND operator_ref IS NULL AND reason IS NULL) OR "
            "(origin = 'OPERATOR_REGULARIZATION' AND invitation_id IS NULL "
            "AND admin_id IS NULL AND operator_ref IS NOT NULL AND reason IS NOT NULL "
            "AND length(btrim(operator_ref)) > 0 AND length(btrim(reason)) > 0)",
            name="ck_sport_authorizations_origin",
        ),
        UniqueConstraint("invitation_id", name="uq_sport_authorizations_invitation"),
    )

    user_id: Mapped[UUID] = mapped_column(Uuid, primary_key=True)
    role: Mapped[str] = mapped_column(String(7))
    origin: Mapped[str] = mapped_column(String(24))
    authorized_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    invitation_id: Mapped[UUID | None] = mapped_column(ForeignKey("gym_invitations.id", ondelete="RESTRICT"))
    admin_id: Mapped[UUID | None] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    operator_ref: Mapped[str | None] = mapped_column(String(200))
    reason: Mapped[str | None] = mapped_column(String(500))


class ActivationToken(Base):
    __tablename__ = "activation_tokens"
    __table_args__ = (
        CheckConstraint("purpose = 'ACCOUNT_ACTIVATION'", name="ck_activation_tokens_purpose"),
        CheckConstraint("digest ~ '^[0-9a-f]{64}$'", name="ck_activation_tokens_digest"),
        CheckConstraint(
            "expires_at > issued_at "
            "AND (consumed_at IS NULL OR (consumed_at >= issued_at AND consumed_at < expires_at)) "
            "AND (revoked_at IS NULL OR revoked_at >= issued_at) "
            "AND (consumed_at IS NULL OR revoked_at IS NULL)",
            name="ck_activation_tokens_dates",
        ),
        UniqueConstraint("digest", name="uq_activation_tokens_digest"),
        Index("ix_activation_tokens_user_purpose", "user_id", "purpose"),
        Index(
            "uq_activation_tokens_unclosed", "user_id", "purpose", unique=True,
            postgresql_where=text("consumed_at IS NULL AND revoked_at IS NULL"),
        ),
    )

    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    user_id: Mapped[UUID] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    purpose: Mapped[str] = mapped_column(String(18))
    digest: Mapped[str] = mapped_column(String(64))
    issued_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    expires_at: Mapped[datetime] = mapped_column(DateTime(timezone=True))
    consumed_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))
    revoked_at: Mapped[datetime | None] = mapped_column(DateTime(timezone=True))


class ActivationEmailAttempt(Base):
    __tablename__ = "activation_email_attempts"
    __table_args__ = (
        CheckConstraint("status IN ('PENDING', 'ACCEPTED', 'FAILED', 'UNKNOWN')", name="ck_activation_email_status"),
        CheckConstraint("updated_at >= created_at", name="ck_activation_email_dates"),
        CheckConstraint(
            "error_code IS NULL OR (status IN ('FAILED', 'UNKNOWN') AND error_code ~ '^[A-Z][A-Z0-9_]{0,63}$')",
            name="ck_activation_email_error_code",
        ),
        UniqueConstraint("token_id", name="uq_activation_email_token"),
    )

    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    token_id: Mapped[UUID] = mapped_column(ForeignKey("activation_tokens.id", ondelete="RESTRICT"))
    status: Mapped[str] = mapped_column(String(8), default="PENDING", server_default="PENDING")
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    updated_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now, onupdate=utc_now)
    provider_ref: Mapped[str | None] = mapped_column(String(200))
    error_code: Mapped[str | None] = mapped_column(String(64))


class AdminOperation(Base):
    __tablename__ = "admin_operations"
    __table_args__ = (
        CheckConstraint(
            "(admin_id IS NOT NULL AND operator_ref IS NULL AND idempotency_key IS NOT NULL "
            "AND request_fingerprint IS NOT NULL AND target_user_id IS NOT NULL "
            "AND action IN ('REGISTER', 'RESEND', 'DEACTIVATE', 'REACTIVATE')) OR "
            "(admin_id IS NULL AND operator_ref IS NOT NULL AND length(btrim(operator_ref)) > 0 "
            "AND idempotency_key IS NULL AND request_fingerprint IS NULL "
            "AND action IN ('PROVISION_ADMIN', 'RECOVER_ADMIN', 'REGULARIZE'))",
            name="ck_admin_operations_actor",
        ),
        CheckConstraint(
            "request_fingerprint IS NULL OR request_fingerprint ~ '^[0-9a-f]{64}$'",
            name="ck_admin_operations_fingerprint",
        ),
        CheckConstraint(
            "(reason IS NULL OR length(btrim(reason)) > 0) AND "
            "(action NOT IN ('DEACTIVATE', 'REACTIVATE', 'RECOVER_ADMIN', 'REGULARIZE') OR reason IS NOT NULL) "
            "AND (action <> 'REGISTER' OR reason IS NULL)",
            name="ck_admin_operations_reason",
        ),
        CheckConstraint(
            "result_code ~ '^[A-Z][A-Z0-9_]{0,63}$' AND "
            "(result_status IS NULL OR "
            "(action IN ('REGISTER', 'RESEND') AND result_status = 'PENDING_ACTIVATION') OR "
            "(action = 'DEACTIVATE' AND result_status = 'INACTIVE') OR "
            "(action = 'REACTIVATE' AND result_status IN ('ACTIVE', 'PENDING_ACTIVATION')) OR "
            "(action IN ('PROVISION_ADMIN', 'RECOVER_ADMIN') AND result_status IN ('ACTIVE', 'INACTIVE')) OR "
            "(action = 'REGULARIZE' AND result_status IN ('ACTIVE', 'INACTIVE', 'PENDING_ACTIVATION'))) "
            "AND (result_attempt_id IS NULL OR action IN ('REGISTER', 'RESEND'))",
            name="ck_admin_operations_receipt",
        ),
        UniqueConstraint("admin_id", "action", "idempotency_key", name="uq_admin_operations_idempotency"),
        Index("ix_admin_operations_target_created", "target_user_id", "created_at"),
    )

    id: Mapped[UUID] = mapped_column(Uuid, primary_key=True, default=uuid4)
    admin_id: Mapped[UUID | None] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    operator_ref: Mapped[str | None] = mapped_column(String(200))
    action: Mapped[str] = mapped_column(String(24))
    target_user_id: Mapped[UUID | None] = mapped_column(ForeignKey("users.id", ondelete="RESTRICT"))
    created_at: Mapped[datetime] = mapped_column(DateTime(timezone=True), default=utc_now)
    reason: Mapped[str | None] = mapped_column(String(500))
    idempotency_key: Mapped[UUID | None] = mapped_column(Uuid)
    request_fingerprint: Mapped[str | None] = mapped_column(String(64))
    result_code: Mapped[str] = mapped_column(String(64))
    result_status: Mapped[str | None] = mapped_column(String(18))
    result_attempt_id: Mapped[UUID | None] = mapped_column(
        ForeignKey("activation_email_attempts.id", ondelete="RESTRICT")
    )
