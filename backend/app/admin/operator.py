from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.admin.model import AdminOperation, SportAuthorization
from app.admin.schemas import PrivateCredentials
from app.coaching.model import TrainerCapacity
from app.coaching.service import lock_coaching
from app.core.errors import ApiError
from app.core.security import hash_password
from app.invitations.service import lock_role
from app.users.model import AccountStatus, User, UserRole


def record_operator(db, operator, action, user, reason=None):
    db.add(AdminOperation(
        operator_ref=operator, action=action, target_user_id=user.id, reason=reason,
        result_code=action, result_status=user.account_status,
    ))


def provision(db: Session, data: PrivateCredentials, operator: str):
    user = User(
        username=data.username, name=data.name, email=data.email,
        password_hash=hash_password(data.password.get_secret_value()), role=UserRole.ADMIN,
        account_status=AccountStatus.ACTIVE,
    )
    db.add(user)
    try:
        db.flush()
    except IntegrityError as error:
        if getattr(error.orig.diag, "constraint_name", None) == "uq_users_single_admin":
            raise ApiError(409, "ADMIN_EXISTS", "Ya existe una cuenta ADMIN.") from None
        raise
    record_operator(db, operator, "PROVISION_ADMIN", user)
    return user.id


def recover(db: Session, data: PrivateCredentials, operator: str, reason: str):
    user = db.scalar(select(User).where(User.role == UserRole.ADMIN).with_for_update())
    if user is None:
        raise ApiError(404, "ADMIN_NOT_FOUND", "Cuenta ADMIN no disponible.")
    user.name, user.email, user.username = data.name, data.email, data.username
    user.password_hash = hash_password(data.password.get_secret_value())
    user.session_version += 1
    record_operator(db, operator, "RECOVER_ADMIN", user, reason)
    return user.id


def regularize(db: Session, user_id, operator: str, reason: str):
    role = db.scalar(select(User.role).where(User.id == user_id))
    if role not in (UserRole.ATHLETE, UserRole.TRAINER):
        raise ApiError(404, "USER_NOT_FOUND", "Usuario deportivo no disponible.")
    lock_role(db, role)
    lock_coaching(db)
    user = db.get(User, user_id, with_for_update=True, populate_existing=True)
    if user is None or user.username is None or user.password_hash is None:
        raise ApiError(409, "ACCOUNT_STATE_CONFLICT", "La cuenta no tiene credenciales históricas.")
    if db.get(SportAuthorization, user_id) is not None:
        raise ApiError(409, "MEMBERSHIP_EXISTS", "La cuenta ya tiene autorización deportiva.")
    if role == UserRole.TRAINER and db.get(TrainerCapacity, user_id) is None:
        db.add(TrainerCapacity(trainer_id=user_id))
    db.add(SportAuthorization(
        user_id=user.id, role=role, origin="OPERATOR_REGULARIZATION",
        operator_ref=operator, reason=reason,
    ))
    record_operator(db, operator, "REGULARIZE", user, reason)
    return user.id
