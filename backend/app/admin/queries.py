from sqlalchemy import func, or_, select, true
from sqlalchemy.orm import Session

from app.admin.mail import observable_status
from app.admin.model import ActivationEmailAttempt, ActivationToken
from app.admin.schemas import AdminPage, AdminRoleCapacity, AdminSummary, AdminUser, AdminUserDetail, MailReceipt, RecentUser
from app.core.config import Settings
from app.core.errors import ApiError
from app.invitations.model import GymInvitation
from app.users.model import AccountStatus as Status
from app.users.model import User

SPORT_ROLES = ("ATHLETE", "TRAINER")
SPORT_USERS = User.role.in_(SPORT_ROLES)
USER_ORDER = (User.created_at.desc(), User.id.asc())


def target_not_found() -> ApiError:
    return ApiError(404, "USER_NOT_FOUND", "Usuario no disponible.")


def summary(db: Session, settings: Settings) -> AdminSummary:
    totals = select(
        func.count().filter(User.role == "ATHLETE").label("registered_athletes"),
        func.count().filter(User.role == "TRAINER").label("registered_trainers"),
        *(func.count().filter(User.account_status == status).label(status.lower()) for status in Status),
        *(func.count().filter(User.role == role, User.account_status != Status.INACTIVE).label("used_" + role)
          for role in SPORT_ROLES),
    ).where(SPORT_USERS).subquery()
    reservations = select(
        *(func.count().filter(GymInvitation.role == role).label("legacy_" + role) for role in SPORT_ROLES),
    ).where(GymInvitation.expires_at > func.statement_timestamp(),
            GymInvitation.revoked_at.is_(None), GymInvitation.consumed_at.is_(None)).subquery()
    recent = select(User.id, User.name, User.role, User.account_status, User.created_at).where(
        SPORT_USERS
    ).order_by(*USER_ORDER).limit(5).subquery()
    rows = db.execute(
        select(*totals.c, *reservations.c, *recent.c)
        .select_from(totals.join(reservations, true()).outerjoin(recent, true()))
        .order_by(recent.c.created_at.desc(), recent.c.id.asc())
    ).mappings().all()
    first = rows[0]
    limits = {"ATHLETE": settings.gym_athlete_limit, "TRAINER": settings.gym_trainer_limit}
    available = {role: max(0, limits[role] - first["used_" + role]) for role in SPORT_ROLES}
    legacy = {role: first["legacy_" + role] for role in SPORT_ROLES}
    operational = {role: max(0, available[role] - legacy[role]) for role in SPORT_ROLES}
    return AdminSummary(
        **{key: first[key] for key in ("registered_athletes", "registered_trainers", "active", "pending_activation", "inactive")},
        available_by_role=available, legacy_reserved_by_role=legacy,
        operational_available_by_role=operational,
        capacity_by_role={
            role: AdminRoleCapacity(
                limit=limits[role], occupied=first["used_" + role], legacy_reserved=legacy[role],
                operational_available=operational[role], target_available=available[role],
            )
            for role in SPORT_ROLES
        },
        recent_users=[RecentUser.model_validate(row) for row in rows if row["id"] is not None],
    )


def users_page(db: Session, query, role, status, limit, offset) -> AdminPage:
    filters = [SPORT_USERS]
    if role is not None:
        filters.append(User.role == role)
    if status is not None:
        filters.append(User.account_status == status)
    if query and (value := query.strip()):
        filters.append(or_(*(field.icontains(value, autoescape=True) for field in (User.name, User.email, User.folio))))
    totals = select(func.count().label("total")).select_from(User).where(*filters).subquery()
    fields = (User.id, User.name, User.role, User.account_status, User.email, User.username,
              User.folio, User.created_at, User.updated_at)
    page = select(*fields).where(*filters).order_by(*USER_ORDER).offset(offset).limit(limit).subquery()
    result = db.execute(
        select(totals.c.total, *page.c).select_from(totals.outerjoin(page, true()))
        .order_by(page.c.created_at.desc(), page.c.id.asc())
    ).mappings().all()
    return AdminPage(total=result[0]["total"], items=[AdminUser.model_validate(row) for row in result if row["id"]])


def user_detail(db: Session, user_id) -> AdminUserDetail:
    user = db.scalar(select(User).where(User.id == user_id, SPORT_USERS))
    if user is None:
        raise target_not_found()
    last = db.scalar(
        select(ActivationEmailAttempt).join(ActivationToken).where(ActivationToken.user_id == user_id)
        .order_by(ActivationToken.issued_at.desc(), ActivationToken.id.desc()).limit(1)
    )
    return AdminUserDetail(**AdminUser.model_validate(user).model_dump(), last_email_attempt=(
        MailReceipt(id=last.id, status=observable_status(last)) if last is not None else None
    ))
