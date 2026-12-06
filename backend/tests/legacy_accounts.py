"""Synthetic pre-cutover data for PostgreSQL regression tests."""
from datetime import timedelta
from hashlib import sha256
from uuid import uuid4

from app.admin.model import SportAuthorization
from app.coaching.model import TrainerCapacity
from app.core.security import hash_password
from app.invitations.model import GymInvitation
from app.users.model import User, utc_now


def historical_invitation(db, role, *, user=None, state="pending"):
    now = utc_now()
    code = uuid4().hex
    row = GymInvitation(
        role=role, code_hash=sha256(code.encode()).hexdigest(), created_at=now - timedelta(days=2),
        expires_at=now - timedelta(days=1) if state == "expired" else now + timedelta(days=1),
        revoked_at=now if state == "revoked" else None,
        consumed_at=now if user is not None else None, consumed_by=user.id if user is not None else None,
    )
    db.add(row)
    db.flush()
    return row, code


def historical_account(db, role, *, name, username, email, password):
    user = User(name=name.strip(), username=username.strip().lower(), email=email.strip().lower(),
                password_hash=hash_password(password), role=role, account_status="ACTIVE")
    db.add(user)
    db.flush()
    invitation, _ = historical_invitation(db, role, user=user)
    db.add(SportAuthorization(user_id=user.id, role=role, origin="LEGACY_INVITATION",
                              invitation_id=invitation.id, authorized_at=invitation.consumed_at))
    if role == "TRAINER":
        db.add(TrainerCapacity(trainer_id=user.id))
    return user, invitation


def deactivate_user(db, user_id):
    """Exercise the administrative state change under the production lock order."""
    from app.admin.service import apply_deactivation
    from app.coaching.service import lock_coaching
    from app.invitations.service import lock_role

    user = db.get(User, user_id)
    lock_role(db, user.role)
    lock_coaching(db)
    db.refresh(user, with_for_update=True)
    apply_deactivation(db, user)
