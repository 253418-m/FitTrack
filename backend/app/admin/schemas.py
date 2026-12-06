from datetime import datetime, timezone
from typing import Literal
from unicodedata import category
from uuid import UUID

from pydantic import BaseModel, ConfigDict, EmailStr, Field, SecretStr, field_validator

from app.users.model import AccountStatus

SportRole = Literal["ATHLETE", "TRAINER"]
MailStatus = Literal["PENDING", "ACCEPTED", "FAILED", "UNKNOWN"]


def normalized_text(value):
    if isinstance(value, str):
        if any(category(char) in {"Cc", "Cf"} for char in value):
            raise ValueError("El texto contiene caracteres de control")
        return value.strip()
    return value


class RegistrationInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    name: str = Field(min_length=1, max_length=100)
    email: EmailStr
    role: SportRole

    @field_validator("name", mode="before")
    @classmethod
    def clean_name(cls, value):
        return normalized_text(value)

    @field_validator("email", mode="before")
    @classmethod
    def clean_email(cls, value):
        return value.strip().lower() if isinstance(value, str) else value

    @field_validator("email")
    @classmethod
    def validate_email_length(cls, value):
        if len(value) > 254:
            raise ValueError("Correo demasiado largo")
        return value.lower()


class ReasonInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    reason: str = Field(min_length=1, max_length=500)

    @field_validator("reason", mode="before")
    @classmethod
    def clean_reason(cls, value):
        return normalized_text(value)


class PrivateCredentials(RegistrationInput):
    role: Literal["ADMIN"] = "ADMIN"
    username: str = Field(min_length=3, max_length=30, pattern=r"^[a-z0-9._]+$")
    password: SecretStr = Field(min_length=8, max_length=128)

    @field_validator("username", mode="before")
    @classmethod
    def clean_username(cls, value):
        return value.strip().lower() if isinstance(value, str) else value


class RecentUser(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    name: str
    role: SportRole
    account_status: AccountStatus


class AdminRoleCapacity(BaseModel):
    limit: int = Field(ge=1, description="Configured capacity for the role.")
    occupied: int = Field(ge=0, description="ACTIVE and PENDING_ACTIVATION accounts.")
    legacy_reserved: int = Field(ge=0, description="Reserved slots from valid unused legacy invitations.")
    operational_available: int = Field(ge=0, description="Free slots after account occupancy and legacy reservations.")
    target_available: int = Field(ge=0, description="Free slots after account occupancy only.")


class AdminSummary(BaseModel):
    registered_athletes: int
    registered_trainers: int
    active: int
    pending_activation: int
    inactive: int
    available_by_role: dict[SportRole, int]
    legacy_reserved_by_role: dict[SportRole, int]
    operational_available_by_role: dict[SportRole, int]
    recent_users: list[RecentUser]
    capacity_by_role: dict[SportRole, AdminRoleCapacity]


class AdminUser(RecentUser):
    email: str
    username: str | None
    folio: str
    created_at: datetime
    updated_at: datetime

    @field_validator("created_at", "updated_at")
    @classmethod
    def utc(cls, value):
        return value.astimezone(timezone.utc)


class MailReceipt(BaseModel):
    id: UUID
    status: MailStatus


class AdminUserDetail(AdminUser):
    last_email_attempt: MailReceipt | None


class AdminPage(BaseModel):
    items: list[AdminUser]
    total: int


class MutationReceipt(BaseModel):
    operation_id: UUID
    user_id: UUID
    role: SportRole
    folio: str
    account_status: AccountStatus
    code: str
    email_attempt: MailReceipt | None
