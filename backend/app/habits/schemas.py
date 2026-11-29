from datetime import date, datetime
from uuid import UUID
from pydantic import BaseModel, ConfigDict, Field, StrictBool, StrictInt, model_validator
from typing import Literal

class Precondition(BaseModel):
    model_config = ConfigDict(extra="forbid")
    expected_reset_generation: StrictInt = Field(ge=0)
    expected_id: UUID | None
    expected_revision: StrictInt | None = Field(ge=1)
    @model_validator(mode="after")
    def paired(self):
        if (self.expected_id is None) != (self.expected_revision is None):
            raise ValueError("UUID y revisión deben proporcionarse juntos")
        return self

class ManualInput(Precondition):
    water_completed: StrictBool
    sleep_completed: StrictBool
    stretching_completed: StrictBool

class StepsInput(Precondition):
    steps: StrictInt = Field(ge=0, le=2147483647)

class DailyResponse(BaseModel):
    reset_generation: int
    exists: bool
    id: UUID | None
    habit_date: date
    water_completed: bool
    sleep_completed: bool
    stretching_completed: bool
    steps: int
    steps_completed: bool
    revision: int | None
    created_at: datetime | None
    updated_at: datetime | None
    completed_count: int
    goal_reached: bool
    progress_percent: int

class WeekDay(BaseModel):
    date: date
    state: Literal["PAST_REACHED", "PAST_NOT_REACHED", "TODAY_PENDING", "TODAY_REACHED", "FUTURE"]
    record: DailyResponse

class Summary(BaseModel):
    business_date: date
    time_zone: Literal["America/Merida"] = "America/Merida"
    today: DailyResponse
    completed_count: int
    goal_reached: bool
    progress_percent: int
    goal_count: int = 3
    total_habits: int = 4
    current_streak: int
    best_streak: int
    week: list[WeekDay]
    history: list[DailyResponse]
