from datetime import date, datetime, timezone
from uuid import UUID
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field, StrictInt, field_validator, model_validator
from app.coaching.schemas import PublicMember

class ExerciseInput(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)
    name: str = Field(min_length=1, max_length=100)
    sets: StrictInt = Field(ge=1, le=100)
    repetitions: StrictInt = Field(ge=1, le=1000)
    position: StrictInt = Field(ge=0, le=99)

class RoutineFields(BaseModel):
    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)
    scheduled_date: date
    name: str = Field(min_length=1, max_length=100)
    muscle_group: str = Field(min_length=1, max_length=100)
    level: Literal["Principiante", "Intermedio", "Avanzado"]
    duration_minutes: StrictInt = Field(ge=1, le=1440)
    exercises: list[ExerciseInput] = Field(min_length=1, max_length=100)

    @field_validator("scheduled_date", mode="before")
    @classmethod
    def calendar_date(cls, value):
        if isinstance(value, str):
            return date.fromisoformat(value) if len(value) == 10 else (_ for _ in ()).throw(ValueError("Fecha ISO requerida"))
        if type(value) is not date:
            raise ValueError("Fecha ISO requerida")
        return value

    @model_validator(mode="after")
    def positions(self):
        if sorted(e.position for e in self.exercises) != list(range(len(self.exercises))):
            raise ValueError("Posiciones consecutivas únicas desde cero")
        return self

class CreateRoutine(RoutineFields):
    athlete_id: UUID

class UpdateRoutine(RoutineFields):
    expected_revision: StrictInt = Field(ge=1)

class ExerciseResponse(ExerciseInput):
    model_config = ConfigDict(from_attributes=True)
    id: UUID
    completed_at: datetime | None = None

class RoutineResponse(BaseModel):
    id: UUID
    relationship_id: UUID
    athlete: PublicMember
    trainer: PublicMember
    scheduled_date: date
    name: str
    muscle_group: str
    level: str
    duration_minutes: int
    status: Literal["COMPLETED", "CANCELLED", "SCHEDULED", "PENDING", "MISSED"]
    cancelled_at: datetime | None
    cancellation_reason: str | None
    completed_at: datetime | None
    created_at: datetime
    updated_at: datetime
    revision: int
    exercises: list[ExerciseResponse]

    @field_validator("created_at", "updated_at", "completed_at", "cancelled_at")
    @classmethod
    def utc_instants(cls, value):
        return value.astimezone(timezone.utc) if value is not None else None
