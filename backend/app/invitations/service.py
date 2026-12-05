"""Locks and historical invitation maintenance. Issuance and consumption are retired."""
from uuid import UUID

from sqlalchemy import func, select, text
from sqlalchemy.orm import Session

from app.invitations.model import GymInvitation


def lock_role(db: Session, role: str) -> None:
    # Stable per-role transaction lock shared by administrative account changes.
    key = {"ATHLETE": 60001, "TRAINER": 60002}[role]
    db.execute(text("SELECT pg_advisory_xact_lock(:key)"), {"key": key})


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
