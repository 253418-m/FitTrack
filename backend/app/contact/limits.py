from functools import lru_cache
from pathlib import Path

from pydantic import Field
from pydantic_settings import BaseSettings, SettingsConfigDict


class ContactLimitSettings(BaseSettings):
    model_config = SettingsConfigDict(env_file=Path(__file__).resolve().parents[2] / ".env", extra="ignore")
    contact_limit_10_minutes: int = Field(default=5, ge=1, le=1000)
    contact_limit_24_hours: int = Field(default=20, ge=1, le=5000)


@lru_cache
def contact_settings() -> ContactLimitSettings:
    return ContactLimitSettings()
