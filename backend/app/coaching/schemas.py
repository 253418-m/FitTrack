from datetime import datetime
from uuid import UUID
from pydantic import BaseModel, ConfigDict
from typing import Literal


class PublicMember(BaseModel):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    name: str
    username: str


class RequestInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    trainer_id: UUID


class RequestResponse(BaseModel):
    id: UUID
    athlete: PublicMember
    trainer: PublicMember
    status: Literal["PENDING", "ACCEPTED", "REJECTED", "CANCELLED"]
    created_at: datetime
    resolved_at: datetime | None


class RelationshipResponse(BaseModel):
    id: UUID
    athlete: PublicMember
    trainer: PublicMember
    started_at: datetime
    ended_at: datetime | None
    ended_by: UUID | None
    end_reason: Literal["PARTICIPANT", "ACCOUNT_DEACTIVATED", "TRAINER_CHANGED", "ADMINISTRATIVE"] | None


class ChangeInput(RequestInput):
    expected_relationship_id: UUID


class CapacityResponse(BaseModel):
    capacity_total: int
    capacity_occupied: int
    capacity_available: int


class TrainerProfile(PublicMember, CapacityResponse):
    rating_average: float | None = None
    review_count: int = 0


class CurrentCoaching(BaseModel):
    relationship: RelationshipResponse | None
