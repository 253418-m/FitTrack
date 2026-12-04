from collections.abc import Callable
from time import time

from fastapi import Depends
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from jwt.exceptions import InvalidTokenError
from sqlalchemy.orm import Session

from app.core.config import Settings, get_settings
from app.core.errors import ApiError
from app.core.security import SessionClaims, decode_session
from app.db.session import get_db
from app.users.model import AccountStatus, User, UserRole
from app.users.repository import get_by_id

_bearer = HTTPBearer(auto_error=False)


def unauthenticated(message="Token inválido o expirado.") -> ApiError:
    return ApiError(401, "UNAUTHENTICATED", message, {"WWW-Authenticate": "Bearer"})


def validate_user(user: User | None, claims: SessionClaims) -> User:
    if user is None or not user.is_active:
        raise unauthenticated()
    if claims.version is not None and (
        user.account_status != AccountStatus.ACTIVE
        or user.session_version != claims.version
        or time() >= claims.expires_at
        or not user.username
        or not user.password_hash
    ):
        raise unauthenticated()
    return user


def get_current_user(
    credentials: HTTPAuthorizationCredentials | None = Depends(_bearer),
    db: Session = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> User:
    if credentials is None:
        raise unauthenticated("Autenticación requerida.")
    try:
        claims = decode_session(credentials.credentials, settings)
    except (InvalidTokenError, ValueError, TypeError, KeyError):
        raise unauthenticated() from None
    user = validate_user(get_by_id(db, claims.user_id), claims)
    if settings.p09_isolated:
        db.info["p09_session"] = claims
        db.info["p09_membership"] = True
    return user


def revalidate_session(db: Session, *, lock_user=False) -> User | None:
    """Refresh the authenticated actor after the caller takes its ordered locks."""
    claims = db.info.get("p09_session")
    if claims is None:
        return None
    return validate_user(
        db.get(User, claims.user_id, populate_existing=True, with_for_update=lock_user),
        claims,
    )


def require_roles(*allowed: UserRole) -> Callable[..., User]:
    def dependency(user: User = Depends(get_current_user)) -> User:
        if user.role not in allowed:
            raise ApiError(403, "FORBIDDEN", "Acceso no permitido.")
        return user

    return dependency
