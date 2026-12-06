from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, Header, Query
from pydantic import BaseModel
from sqlalchemy.orm import Session

from app.admin import queries, service
from app.admin.mail import ActivationTransport, get_activation_transport
from app.admin.schemas import AdminPage, AdminSummary, AdminUserDetail, MutationReceipt, ReasonInput, RegistrationInput, SportRole
from app.auth.dependencies import require_roles
from app.core.config import Settings, get_settings
from app.core.errors import ApiError
from app.db.session import get_db
from app.users.model import AccountStatus, User, UserRole

class ErrorBody(BaseModel):
    code: str
    message: str
    details: list[dict[str, str]]


class ErrorResponse(BaseModel):
    error: ErrorBody


responses = {status: {"model": ErrorResponse} for status in (401, 403, 422, 503)}
mutation_errors = {409: {"model": ErrorResponse}}
target_errors = {404: {"model": ErrorResponse}}
rate_error = {429: {
    "model": ErrorResponse,
    "headers": {"Retry-After": {"schema": {"type": "integer"}}},
}}
router = APIRouter(prefix="/api/v1/admin", tags=["admin"], responses=responses)
admin_role = require_roles(UserRole.ADMIN)


def isolated_admin(
    actor: Annotated[User, Depends(admin_role)],
    settings: Annotated[Settings, Depends(get_settings)],
) -> User:
    if not settings.p09_isolated:
        raise ApiError(404, "NOT_FOUND", "Recurso no disponible.")
    return actor


Admin = Annotated[User, Depends(isolated_admin)]
Database = Annotated[Session, Depends(get_db)]
Configuration = Annotated[Settings, Depends(get_settings)]
Key = Annotated[UUID, Header(alias="Idempotency-Key")]
Transport = Annotated[ActivationTransport, Depends(get_activation_transport)]


@router.get("/summary", response_model=AdminSummary)
def summary(actor: Admin, db: Database, settings: Configuration):
    return queries.summary(db, settings)


@router.post("/users", response_model=MutationReceipt, status_code=201, responses=mutation_errors)
def register(data: RegistrationInput, actor: Admin, db: Database, key: Key,
             settings: Configuration, transport: Transport):
    return service.register(db, actor, data, key, settings, transport)


@router.get("/users", response_model=AdminPage)
def listing(actor: Admin, db: Database, query: Annotated[str | None, Query(max_length=100)] = None,
            role: SportRole | None = None, status: AccountStatus | None = None,
            limit: Annotated[int, Query(ge=1, le=50)] = 20, offset: Annotated[int, Query(ge=0)] = 0):
    return queries.users_page(db, query, role, status, limit, offset)


@router.get("/users/{id}", response_model=AdminUserDetail, responses=target_errors)
def detail(id: UUID, actor: Admin, db: Database):
    return queries.user_detail(db, id)


@router.post("/users/{id}/activation/resend", response_model=MutationReceipt,
             responses=target_errors | mutation_errors | rate_error)
def resend(id: UUID, actor: Admin, db: Database, key: Key, settings: Configuration, transport: Transport):
    return service.resend(db, actor, id, key, settings, transport)


@router.post("/users/{id}/deactivate", response_model=MutationReceipt, responses=target_errors | mutation_errors)
def deactivate(id: UUID, data: ReasonInput, actor: Admin, db: Database, key: Key, settings: Configuration):
    return service.change_state(db, actor, id, data, key, settings, deactivate=True)


@router.post("/users/{id}/reactivate", response_model=MutationReceipt, responses=target_errors | mutation_errors)
def reactivate(id: UUID, data: ReasonInput, actor: Admin, db: Database, key: Key, settings: Configuration):
    return service.change_state(db, actor, id, data, key, settings, deactivate=False)
