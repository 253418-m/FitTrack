"""Transaction-scoped persistence used by the future administrative services."""

from datetime import timedelta
from hmac import compare_digest
from uuid import UUID

from sqlalchemy import func, select, update
from sqlalchemy.orm import Session

from app.admin.model import ActivationEmailAttempt, ActivationToken, AdminOperation, SportAuthorization
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.service import invitation_reservations, lock_role
from app.users.model import AccountStatus, User, UserRole


def authorized_sport_member():
    """Correlated predicate for queries over User, independent of historical invitations."""
    evidence = (
        select(SportAuthorization.user_id)
        .where(SportAuthorization.user_id == User.id, SportAuthorization.role == User.role)
        .correlate(User)
        .exists()
    )
    return (User.account_status == AccountStatus.ACTIVE) & evidence


def sport_capacity(db: Session, role: UserRole, settings: Settings, *, include_legacy_reservations=False):
    if role not in (UserRole.ATHLETE, UserRole.TRAINER):
        raise ValueError("El rol no consume cupos deportivos")
    limit = settings.gym_athlete_limit if role == UserRole.ATHLETE else settings.gym_trainer_limit
    active, pending = db.execute(
        select(
            func.count().filter(User.account_status == AccountStatus.ACTIVE),
            func.count().filter(User.account_status == AccountStatus.PENDING_ACTIVATION),
        ).where(User.role == role)
    ).one()
    reserved = pending
    if include_legacy_reservations:
        reserved += invitation_reservations(db, role)
    return {"limit": limit, "active": active, "reserved": reserved, "available": max(0, limit - active - reserved)}


def lock_available_sport_slot(
    db: Session, role: UserRole, settings: Settings, *, include_legacy_reservations=True
) -> None:
    """Acquire before coaching/user locks and hold until the caller commits its reservation."""
    if role not in (UserRole.ATHLETE, UserRole.TRAINER):
        raise ValueError("El rol no consume cupos deportivos")
    lock_role(db, role)
    require_sport_slot(db, role, settings, include_legacy_reservations=include_legacy_reservations)


def require_sport_slot(db: Session, role: UserRole, settings: Settings, *, include_legacy_reservations=True):
    """Require a slot after the caller has acquired the role lock."""
    if not sport_capacity(db, role, settings, include_legacy_reservations=include_legacy_reservations)["available"]:
        raise ApiError(409, "GYM_CAPACITY_REACHED", "No hay cupo disponible.")


def replace_activation_digest(db: Session, user_id: UUID, digest: str) -> ActivationEmailAttempt:
    """Store the caller-supplied digest, rotate the link and reserve one mail attempt."""
    user = db.get(User, user_id, with_for_update=True, populate_existing=True)
    if user is None or user.role == UserRole.ADMIN or user.account_status != AccountStatus.PENDING_ACTIVATION:
        raise ApiError(409, "ACTIVATION_NOT_ELIGIBLE", "La cuenta no admite activación.")
    now = db.scalar(select(func.clock_timestamp()))
    purpose = "ACCOUNT_ACTIVATION"
    db.execute(
        update(ActivationToken)
        .where(
            ActivationToken.user_id == user_id,
            ActivationToken.purpose == purpose,
            ActivationToken.consumed_at.is_(None),
            ActivationToken.revoked_at.is_(None),
        )
        .values(revoked_at=now)
    )
    token = ActivationToken(
        user_id=user_id, purpose=purpose, digest=digest, issued_at=now,
        expires_at=now + timedelta(hours=24),
    )
    db.add(token)
    db.flush()
    attempt = ActivationEmailAttempt(token_id=token.id, created_at=now, updated_at=now)
    db.add(attempt)
    db.flush()
    return attempt


def find_operation_receipt(
    db: Session, admin_id: UUID, action: str, key: UUID, fingerprint: str
) -> AdminOperation | None:
    """Read an existing outcome. The caller supplies a fingerprint of allowed fields only."""
    receipt = db.scalar(
        select(AdminOperation).where(
            AdminOperation.admin_id == admin_id,
            AdminOperation.action == action,
            AdminOperation.idempotency_key == key,
        )
    )
    if receipt is not None and not compare_digest(receipt.request_fingerprint, fingerprint):
        raise ApiError(409, "IDEMPOTENCY_CONFLICT", "La clave corresponde a otra solicitud.")
    return receipt
