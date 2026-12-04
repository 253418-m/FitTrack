import hashlib
import re
import secrets
from datetime import timedelta
from uuid import UUID

from sqlalchemy import func, select, text
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.orm import Session
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.model import GymInvitation
from app.users.model import User, UserRole


INVITATION_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
MAX_GENERATION_ATTEMPTS = 5
_SHORT_CODE = re.compile(
    rf"(?:[{INVITATION_ALPHABET}]{{12}}|[{INVITATION_ALPHABET}]{{4}}(?:-[{INVITATION_ALPHABET}]{{4}}){{2}})",
    re.IGNORECASE | re.ASCII,
)


def canonical_short_code(code: str) -> str | None:
    trimmed = code.strip()
    if len(code) <= 128 and _SHORT_CODE.fullmatch(trimmed):
        return trimmed.replace("-", "").upper()
    return None


def code_hash(code: str) -> str:
    canonical = canonical_short_code(code) or code
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def lock_role(db: Session, role: str) -> None:
    # Stable per-role transaction lock shared by issuance, consumption, revoke and deactivation.
    key = {"ATHLETE": 60001, "TRAINER": 60002}[role]
    db.execute(text("SELECT pg_advisory_xact_lock(:key)"), {"key": key})


def invitation_reservations(db: Session, role: str) -> int:
    return db.scalar(select(func.count()).select_from(GymInvitation).where(
        GymInvitation.role == role, GymInvitation.expires_at > func.clock_timestamp(),
        GymInvitation.revoked_at.is_(None), GymInvitation.consumed_at.is_(None)))


def capacity(db: Session, role: str, settings: Settings) -> dict:
    active = db.scalar(select(func.count()).select_from(User).where(User.role == role, User.is_active.is_(True)))
    pending = invitation_reservations(db, role)
    if settings.p09_isolated:
        pending += db.scalar(select(func.count()).select_from(User).where(
            User.role == role, User.account_status == 'PENDING_ACTIVATION'
        ))
    limit = settings.gym_athlete_limit if role == "ATHLETE" else settings.gym_trainer_limit
    return {"role": role, "limit": limit, "active": active, "reserved": pending, "available": max(0, limit-active-pending)}


def create_invitation(db: Session, role: str, settings: Settings) -> tuple[GymInvitation, str]:
    role = UserRole(role).value
    if role == "ADMIN":
        raise ValueError("Las invitaciones son deportivas")
    lock_role(db, role)
    if capacity(db, role, settings)["available"] == 0:
        raise ApiError(409, "GYM_CAPACITY_REACHED", "No hay cupo disponible.")
    now = db.scalar(select(func.clock_timestamp()))
    for _ in range(MAX_GENERATION_ATTEMPTS):
        code = "".join(secrets.choice(INVITATION_ALPHABET) for _ in range(12))
        statement = insert(GymInvitation).values(
            code_hash=code_hash(code), role=role, created_at=now,
            expires_at=now + timedelta(hours=settings.invitation_expire_hours),
        ).on_conflict_do_nothing(index_elements=[GymInvitation.code_hash]).returning(GymInvitation)
        invitation = db.scalar(statement)
        if invitation is not None:
            return invitation, "-".join(code[i:i + 4] for i in range(0, 12, 4))
    raise ApiError(503, "SERVICE_UNAVAILABLE", "No se pudo generar la invitación. Intenta de nuevo.")


def invitation_for_registration(db: Session, code: str, settings: Settings) -> GymInvitation:
    invitation = db.scalar(select(GymInvitation).where(GymInvitation.code_hash == code_hash(code)))
    if invitation is None:
        raise ApiError(400, "INVALID_INVITATION", "Invitación no válida.")
    lock_role(db, invitation.role)
    invitation = db.scalar(select(GymInvitation).where(GymInvitation.id == invitation.id)
                           .with_for_update().execution_options(populate_existing=True))
    now = db.scalar(select(func.clock_timestamp()))
    if invitation.consumed_at or invitation.revoked_at or invitation.expires_at <= now:
        raise ApiError(400, "INVALID_INVITATION", "Invitación no válida.")
    status = capacity(db, invitation.role, settings)
    if status["active"] >= status["limit"] or status["active"] + status["reserved"] > status["limit"]:
        raise ApiError(409, "GYM_CAPACITY_REACHED", "No hay cupo disponible.")
    return invitation


def revoke_invitation(db: Session, invitation_id: UUID) -> None:
    item = db.get(GymInvitation, invitation_id)
    if item is None:
        raise ValueError("Invitación inexistente")
    lock_role(db, item.role)
    db.refresh(item, with_for_update=True)
    if item.consumed_at is not None:
        raise ValueError("No se puede revocar una invitación consumida")
    if item.revoked_at is None:
        item.revoked_at = db.scalar(select(func.clock_timestamp()))


def deactivate_user(db: Session, user_id: UUID) -> None:
    user = db.get(User, user_id)
    if user is None:
        raise ValueError("Usuario inexistente")
    lock_role(db, user.role)
    from app.coaching.service import lock_coaching, deactivate_coaching
    lock_coaching(db)
    db.refresh(user, with_for_update=True)
    user.is_active = False
    deactivate_coaching(db, user.id)
