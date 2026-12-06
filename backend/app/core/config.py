from functools import lru_cache
from pathlib import Path
from typing import Literal
from urllib.parse import urlsplit

from pydantic import EmailStr, Field, SecretStr, field_validator, model_validator
from pydantic_settings import BaseSettings, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=Path(__file__).resolve().parents[2] / ".env",
        extra="ignore",
    )

    gym_athlete_limit: int = Field(default=100, ge=1)
    gym_trainer_limit: int = Field(default=10, ge=1)
    app_env: Literal["development", "test", "production"] = "development"
    fcm_enabled: bool = False
    p09_isolated: bool = False
    activation_resend_seconds: int = Field(default=60, ge=1, le=86400)
    activation_public_origin: str | None = None
    activation_allow_http_loopback: bool = False
    activation_mail_enabled: bool = False
    activation_mail_from: EmailStr | None = None
    activation_smtp_host: str | None = None
    activation_smtp_port: int = Field(default=587, ge=1, le=65535)
    activation_smtp_username: str | None = None
    activation_smtp_password: SecretStr | None = None
    activation_smtp_timeout_seconds: float = Field(default=5, gt=0, le=30)
    activation_smtp_tls: Literal["starttls", "implicit"] = "starttls"
    activation_smtp_plaintext_loopback: bool = False
    database_url: SecretStr
    test_database_url: SecretStr | None = None
    jwt_secret_key: SecretStr
    jwt_access_token_expire_minutes: int = Field(default=1440, ge=1, le=1440)

    @model_validator(mode="after")
    def validate_activation_config(self):
        if self.p09_isolated and (self.app_env != "test" or self.fcm_enabled):
            raise ValueError("P09_ISOLATED requiere APP_ENV=test y FCM_ENABLED=false")
        isolated = self.p09_isolated
        if self.activation_allow_http_loopback and not isolated:
            raise ValueError("HTTP de activación solo está permitido en P09 aislado")
        if self.activation_public_origin is not None:
            origin = self.activation_public_origin
            parsed = urlsplit(origin)
            if (
                any(ch.isspace() or ord(ch) < 32 for ch in origin)
                or not parsed.hostname or parsed.username is not None or parsed.password is not None
                or parsed.query or parsed.fragment or "?" in origin or "#" in origin or "\\" in origin
                or parsed.path not in ("", "/") or parsed.port == 0 or parsed.netloc.endswith(":")
                or "%" in parsed.netloc
                or (parsed.scheme != "https" and not (
                    parsed.scheme == "http" and isolated and self.activation_allow_http_loopback
                    and parsed.hostname in ("127.0.0.1", "::1")
                ))
            ):
                raise ValueError("Origen público de activación inválido")
            authority = parsed.netloc.lower()
            default_port = 443 if parsed.scheme == "https" else 80
            if parsed.port == default_port:
                authority = authority.rsplit(":", 1)[0]
            self.activation_public_origin = f"{parsed.scheme}://{authority}"
        if self.activation_smtp_plaintext_loopback and (
            not isolated or self.activation_smtp_host not in ("127.0.0.1", "::1")
            or self.activation_smtp_username is not None or self.activation_smtp_password is not None
        ):
            raise ValueError("SMTP sin TLS solo está permitido en pruebas loopback sin credenciales")
        if self.activation_mail_enabled and (
            not self.activation_public_origin or not self.activation_mail_from or not self.activation_smtp_host
            or bool(self.activation_smtp_username) != bool(self.activation_smtp_password)
        ):
            raise ValueError("Configuración de correo de activación incompleta")
        return self

    @field_validator("jwt_secret_key")
    @classmethod
    def validate_secret(cls, value: SecretStr) -> SecretStr:
        secret = value.get_secret_value()
        if len(secret.encode("utf-8")) < 32 or "<" in secret or ">" in secret:
            raise ValueError("JWT_SECRET_KEY requiere al menos 32 bytes aleatorios sin marcadores")
        return value

    @field_validator("database_url")
    @classmethod
    def validate_database_url(cls, value: SecretStr) -> SecretStr:
        if not value.get_secret_value().startswith("postgresql+psycopg://"):
            raise ValueError("DATABASE_URL debe usar PostgreSQL con psycopg")
        return value


@lru_cache
def get_settings() -> Settings:
    return Settings()
