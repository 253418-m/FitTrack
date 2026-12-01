from typing import Annotated
from uuid import UUID

from pydantic import AwareDatetime, BaseModel, ConfigDict, StringConstraints, field_validator


class ContactRequest(BaseModel):
    model_config = ConfigDict(extra="forbid")
    subject: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=120)]
    message: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=2000)]

    @field_validator("subject", "message")
    @classmethod
    def reject_null_character(cls, value: str) -> str:
        if "\x00" in value:
            raise ValueError("Null characters are not allowed")
        return value


class ContactReceipt(BaseModel):
    id: UUID
    created_at: AwareDatetime


class ContactErrorDetail(BaseModel):
    field: str
    message: str


class ContactError(BaseModel):
    code: str
    message: str
    details: list[ContactErrorDetail]


class ContactErrorResponse(BaseModel):
    error: ContactError
