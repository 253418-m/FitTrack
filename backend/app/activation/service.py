from dataclasses import dataclass
from hashlib import sha256
import re
from uuid import UUID

from sqlalchemy import exists, func, select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.admin.model import ActivationToken, SportAuthorization
from app.core.security import hash_password
from app.invitations.service import lock_role
from app.users.model import AccountStatus, User, UserRole

TOKEN = re.compile(r"[A-Za-z0-9_-]{43}", re.ASCII)
PURPOSE = "ACCOUNT_ACTIVATION"
SPORT_ROLES = (UserRole.ATHLETE, UserRole.TRAINER)


class InvalidLink(Exception):
    pass


class UsernameUnavailable(Exception):
    pass


@dataclass(frozen=True)
class Target:
    user_id: UUID
    role: UserRole
    email: str


def digest(token: str) -> str:
    if not TOKEN.fullmatch(token):
        raise InvalidLink()
    return sha256(token.encode("ascii")).hexdigest()


def eligible_link(db: Session, token_hash: str) -> Target:
    row = db.execute(
        select(User.id, User.role, User.email)
        .join(ActivationToken, ActivationToken.user_id == User.id)
        .where(
            ActivationToken.digest == token_hash, ActivationToken.purpose == PURPOSE,
            ActivationToken.consumed_at.is_(None), ActivationToken.revoked_at.is_(None),
            ActivationToken.expires_at > func.clock_timestamp(),
            User.role.in_(SPORT_ROLES), User.account_status == AccountStatus.PENDING_ACTIVATION,
            exists().where(SportAuthorization.user_id == User.id, SportAuthorization.role == User.role),
        )
    ).one_or_none()
    if row is None:
        raise InvalidLink()
    return Target(row.id, UserRole(row.role), row.email)


def activate(db: Session, token_hash: str, username: str, password: str) -> None:
    initial = eligible_link(db, token_hash)
    # Hash before taking locks. Recheck eligibility under the role and user locks.
    password_hash = hash_password(password)
    lock_role(db, initial.role)
    account = db.get(User, initial.user_id, with_for_update=True, populate_existing=True)
    if account is None:
        raise InvalidLink()
    eligible_link(db, token_hash)
    token = db.scalar(
        select(ActivationToken).where(ActivationToken.digest == token_hash)
        .with_for_update().execution_options(populate_existing=True)
    )
    now = db.scalar(select(func.clock_timestamp()))
    if token is None or token.consumed_at or token.revoked_at or token.expires_at <= now:
        raise InvalidLink()
    if db.scalar(select(exists().where(User.username == username))):
        raise UsernameUnavailable()
    account.username = username
    account.password_hash = password_hash
    account.account_status = AccountStatus.ACTIVE
    token.consumed_at = now
    try:
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        if getattr(getattr(exc.orig, "diag", None), "constraint_name", None) == "users_username_key":
            raise UsernameUnavailable() from None
        raise
