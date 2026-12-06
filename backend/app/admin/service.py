from dataclasses import dataclass, field
from hashlib import sha256
from hmac import digest as hmac_digest
import json
from math import ceil
from secrets import token_urlsafe
from uuid import UUID

from sqlalchemy import delete, func, select, update
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.admin.mail import ActivationTransport, MailResult, STALE_PENDING, observable_status
from app.admin.model import ActivationEmailAttempt, ActivationToken, AdminOperation, SportAuthorization
from app.admin.queries import SPORT_USERS, target_not_found
from app.admin.repository import find_operation_receipt, replace_activation_digest, require_sport_slot
from app.admin.schemas import MailReceipt, MutationReceipt, ReasonInput, RegistrationInput
from app.auth.dependencies import revalidate_session
from app.coaching.model import TrainerCapacity
from app.coaching.service import deactivate_coaching, lock_coaching
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.service import lock_role
from app.push.model import Device
from app.users.model import AccountStatus as Status
from app.users.model import User, UserRole


@dataclass(frozen=True)
class PendingMail:
    email: str = field(repr=False)
    attempt_id: UUID
    token: str = field(repr=False)


def fingerprint(settings, allowed_fields):
    key = settings.jwt_secret_key.get_secret_value().encode()
    payload = json.dumps(allowed_fields, sort_keys=True, separators=(",", ":"), ensure_ascii=False).encode()
    return hmac_digest(key, b"fittrack:p09:idempotency:v1\0" + payload, "sha256").hex()


def begin_operation(db, actor, settings, action, key, fields):
    # The singleton ADMIN row is the transaction-scoped idempotency mutex.
    # Role/coaching locks, if needed, have already been taken.
    fresh = revalidate_session(db, lock_user=True)
    if fresh is None or fresh.id != actor.id or fresh.role != UserRole.ADMIN:
        raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
    request_hash = fingerprint(settings, fields)
    return request_hash, find_operation_receipt(db, actor.id, action, key, request_hash)


def receipt(db: Session, operation: AdminOperation) -> MutationReceipt:
    user = db.get(User, operation.target_user_id)
    attempt = db.get(ActivationEmailAttempt, operation.result_attempt_id) if operation.result_attempt_id else None
    return MutationReceipt(
        operation_id=operation.id, user_id=user.id, role=user.role, folio=user.folio,
        account_status=operation.result_status, code=operation.result_code,
        email_attempt=MailReceipt(id=attempt.id, status=observable_status(attempt)) if attempt else None,
    )


def record(db, actor, user, action, key, request_hash, code, *, reason=None, mail=None):
    operation = AdminOperation(
        admin_id=actor.id, target_user_id=user.id, action=action, idempotency_key=key,
        request_fingerprint=request_hash, reason=reason, result_code=code,
        result_status=user.account_status, result_attempt_id=mail.attempt_id if mail else None,
    )
    db.add(operation)
    db.flush()
    return receipt(db, operation)


def prepare_mail(db: Session, user: User) -> PendingMail:
    raw = token_urlsafe(32)
    attempt = replace_activation_digest(db, user.id, sha256(raw.encode("ascii")).hexdigest())
    return PendingMail(user.email, attempt.id, raw)


def send_after_commit(db: Session, transport: ActivationTransport, mail: PendingMail) -> MailReceipt:
    # PENDING = never claimed. UNKNOWN is durable before any external I/O.
    # A crash cannot cause automatic redelivery on an idempotent replay.
    live_token = select(ActivationToken.id).where(
        ActivationToken.consumed_at.is_(None), ActivationToken.revoked_at.is_(None),
        ActivationToken.expires_at > func.clock_timestamp(),
    )
    claimed = db.execute(update(ActivationEmailAttempt).where(
        ActivationEmailAttempt.id == mail.attempt_id, ActivationEmailAttempt.status == "PENDING",
        ActivationEmailAttempt.created_at > func.clock_timestamp() - STALE_PENDING,
        ActivationEmailAttempt.token_id.in_(live_token),
    ).values(status="UNKNOWN", updated_at=func.clock_timestamp())).rowcount
    if not claimed:
        db.execute(update(ActivationEmailAttempt).where(
            ActivationEmailAttempt.id == mail.attempt_id, ActivationEmailAttempt.status == "PENDING",
        ).values(status="UNKNOWN", error_code="TRANSPORT_UNKNOWN", updated_at=func.clock_timestamp()))
    db.commit()
    if not claimed:
        return MailReceipt(id=mail.attempt_id, status="UNKNOWN")
    try:
        outcome = transport.deliver(mail.email, mail.token)
    except Exception:
        outcome = MailResult("UNKNOWN", "TRANSPORT_UNKNOWN")

    # Persist only the outcome, never untrusted provider messages or addresses.
    code = {
        "ACCEPTED": None, "FAILED": "TRANSPORT_FAILED", "UNKNOWN": "TRANSPORT_UNKNOWN",
    }.get(outcome.status)
    safe_codes = {"TRANSPORT_DISABLED", "SMTP_REJECTED", "SMTP_UNAVAILABLE", "SMTP_UNCERTAIN"}
    if outcome.status != "ACCEPTED" and outcome.error_code in safe_codes:
        code = outcome.error_code
    db.execute(update(ActivationEmailAttempt).where(
        ActivationEmailAttempt.id == mail.attempt_id,
    ).values(status=outcome.status, error_code=code, updated_at=func.clock_timestamp()))
    db.commit()
    return MailReceipt(id=mail.attempt_id, status=outcome.status)


def register(db: Session, actor: User, data: RegistrationInput, key: UUID,
             settings: Settings, transport: ActivationTransport) -> MutationReceipt:
    role = UserRole(data.role)
    lock_role(db, role)
    request_hash, previous = begin_operation(db, actor, settings, "REGISTER", key, data.model_dump())
    if previous is not None:
        return receipt(db, previous)
    require_sport_slot(db, role, settings)
    user = User(name=data.name, email=data.email, role=role, account_status=Status.PENDING_ACTIVATION)
    db.add(user)
    try:
        db.flush()
        db.add(SportAuthorization(user_id=user.id, role=role, origin="ADMIN_REGISTRATION", admin_id=actor.id))
        if role == UserRole.TRAINER:
            db.add(TrainerCapacity(trainer_id=user.id))
        mail = prepare_mail(db, user)
        result = record(db, actor, user, "REGISTER", key, request_hash, "USER_CREATED", mail=mail)
        db.commit()
    except IntegrityError as error:
        db.rollback()
        if getattr(error.orig.diag, "constraint_name", None) == "users_email_key":
            raise ApiError(409, "EMAIL_CONFLICT", "El correo ya está registrado.") from None
        raise
    result.email_attempt = send_after_commit(db, transport, mail)
    return result


def lock_target(db: Session, user_id: UUID) -> User:
    user = db.scalar(select(User).where(User.id == user_id, SPORT_USERS)
                     .with_for_update().execution_options(populate_existing=True))
    if user is None:
        raise target_not_found()
    return user


def resend(db: Session, actor: User, user_id: UUID, key: UUID,
           settings: Settings, transport: ActivationTransport) -> MutationReceipt:
    request_hash, previous = begin_operation(db, actor, settings, "RESEND", key, {"id": str(user_id)})
    if previous is not None:
        return receipt(db, previous)
    user = lock_target(db, user_id)
    if user.account_status != Status.PENDING_ACTIVATION:
        raise ApiError(409, "ACTIVATION_NOT_ELIGIBLE", "La cuenta no admite activación.")
    last = db.scalar(select(func.max(ActivationToken.issued_at)).where(ActivationToken.user_id == user_id))
    if last is not None:
        now = db.scalar(select(func.clock_timestamp()))
        wait = ceil(settings.activation_resend_seconds - (now - last).total_seconds())
        if wait > 0:
            raise ApiError(429, "RATE_LIMITED", "Espera antes de reenviar el enlace.", {"Retry-After": str(wait)})
    mail = prepare_mail(db, user)
    result = record(db, actor, user, "RESEND", key, request_hash, "ACTIVATION_PREPARED", mail=mail)
    db.commit()
    result.email_attempt = send_after_commit(db, transport, mail)
    return result


def apply_deactivation(db: Session, target: User) -> None:
    """Apply P09 deactivation with role, coaching and target locks already held."""
    target.account_status = Status.INACTIVE
    target.session_version += 1
    db.execute(update(ActivationToken).where(
        ActivationToken.user_id == target.id,
        ActivationToken.consumed_at.is_(None), ActivationToken.revoked_at.is_(None),
    ).values(revoked_at=func.clock_timestamp()))
    db.execute(delete(Device).where(Device.user_id == target.id))
    deactivate_coaching(db, target.id)


def change_state(db: Session, actor: User, user_id: UUID, data: ReasonInput, key: UUID,
                 settings: Settings, *, deactivate: bool) -> MutationReceipt:
    role = db.scalar(select(User.role).where(User.id == user_id, SPORT_USERS))
    if role is not None:
        lock_role(db, role)
        if deactivate:
            lock_coaching(db)
    action = "DEACTIVATE" if deactivate else "REACTIVATE"
    request_hash, previous = begin_operation(db, actor, settings, action, key, {
        "id": str(user_id), "reason": data.reason,
    })
    if previous is not None:
        return receipt(db, previous)
    target = lock_target(db, user_id)
    if deactivate and target.account_status in (Status.ACTIVE, Status.PENDING_ACTIVATION):
        apply_deactivation(db, target)
        code = "USER_DEACTIVATED"
    elif not deactivate and target.account_status == Status.INACTIVE:
        require_sport_slot(db, UserRole(target.role), settings)
        target.account_status = Status.ACTIVE if target.username else Status.PENDING_ACTIVATION
        code = "USER_REACTIVATED"
    else:
        raise ApiError(409, "ACCOUNT_STATE_CONFLICT", "El estado de la cuenta cambió.")
    result = record(db, actor, target, action, key, request_hash, code, reason=data.reason)
    db.commit()
    return result
