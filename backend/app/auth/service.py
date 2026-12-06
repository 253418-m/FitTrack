from sqlalchemy.orm import Session

from app.auth.schemas import LoginRequest, SessionResponse
from app.core.config import Settings
from app.core.errors import ApiError
from app.core.security import (
    create_access_token,
    verify_missing_user_password,
    verify_password,
)
from app.users.model import AccountStatus, User
from app.users.repository import get_by_email


def session_response(user: User, settings: Settings) -> SessionResponse:
    token, seconds = create_access_token(user.id, settings, user.session_version)
    return SessionResponse(access_token=token, expires_in=seconds, user=user)


def login(db: Session, data: LoginRequest, settings: Settings) -> SessionResponse:
    user = get_by_email(db, str(data.email))
    if user is None or user.password_hash is None:
        verify_missing_user_password(data.password)
        raise ApiError(
            401,
            "INVALID_CREDENTIALS",
            "Correo o contraseña incorrectos.",
            {"WWW-Authenticate": "Bearer"},
        )
    if (not verify_password(data.password, user.password_hash)
            or user.account_status != AccountStatus.ACTIVE or not user.username):
        raise ApiError(
            401,
            "INVALID_CREDENTIALS",
            "Correo o contraseña incorrectos.",
            {"WWW-Authenticate": "Bearer"},
        )
    return session_response(user, settings)
