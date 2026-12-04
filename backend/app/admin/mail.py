from dataclasses import dataclass
from datetime import timedelta
from email.message import EmailMessage
import smtplib
import ssl
from typing import Literal, Protocol
from urllib.parse import urlencode

from fastapi import Depends

from app.activation.templates import render
from app.core.config import Settings, get_settings
from app.users.model import utc_now

STALE_PENDING = timedelta(minutes=5)


@dataclass(frozen=True)
class MailResult:
    status: Literal["ACCEPTED", "FAILED", "UNKNOWN"]
    error_code: str | None = None
    provider_ref: str | None = None


class ActivationTransport(Protocol):
    def deliver(self, email: str, token: str) -> MailResult: ...


class DisabledTransport:
    def deliver(self, email: str, token: str) -> MailResult:
        return MailResult("FAILED", "TRANSPORT_DISABLED")


def observable_status(attempt):
    if attempt.status == "PENDING" and utc_now() - attempt.created_at >= STALE_PENDING:
        return "UNKNOWN"
    return attempt.status


class SMTPTransport:
    def __init__(self, settings: Settings):
        self.settings = settings

    def message(self, email: str, token: str) -> EmailMessage:
        link = self.settings.activation_public_origin + "/activate?" + urlencode({"token": token})
        message = EmailMessage()
        message["Subject"] = "Activa tu cuenta de FitTrack Gym"
        message["From"] = self.settings.activation_mail_from
        message["To"] = email
        message.set_content(
            "El gimnasio registró tu cuenta de FitTrack Gym.\n\n"
            f"Activa tu cuenta: {link}\n\n"
            "El enlace vence en 24 horas y es de un solo uso. "
            "Después podrás iniciar sesión en la aplicación Android. "
            "Si no reconoces el registro, contacta al gimnasio.\n"
        )
        message.add_alternative(str(render("email", link=link)), subtype="html")
        return message

    def deliver(self, email: str, token: str) -> MailResult:
        smtp = None
        sending = False
        try:
            message = self.message(email, token)
            settings = self.settings
            args = (settings.activation_smtp_host, settings.activation_smtp_port)
            context = ssl.create_default_context()
            if settings.activation_smtp_tls == "implicit" and not settings.activation_smtp_plaintext_loopback:
                smtp = smtplib.SMTP_SSL(*args, timeout=settings.activation_smtp_timeout_seconds, context=context)
            else:
                smtp = smtplib.SMTP(*args, timeout=settings.activation_smtp_timeout_seconds)
                if not settings.activation_smtp_plaintext_loopback:
                    smtp.starttls(context=context)
            if settings.activation_smtp_username:
                smtp.login(settings.activation_smtp_username, settings.activation_smtp_password.get_secret_value())
            sending = True
            refused = smtp.send_message(message)
            return MailResult("FAILED", "SMTP_REJECTED") if refused else MailResult("ACCEPTED")
        except (smtplib.SMTPResponseException, smtplib.SMTPRecipientsRefused, smtplib.SMTPNotSupportedError):
            return MailResult("FAILED", "SMTP_REJECTED")
        except (OSError, smtplib.SMTPException):
            return MailResult("UNKNOWN", "SMTP_UNCERTAIN") if sending else MailResult("FAILED", "SMTP_UNAVAILABLE")
        finally:
            if smtp is not None:
                try:
                    smtp.close()
                except OSError:
                    pass


def get_activation_transport(settings: Settings = Depends(get_settings)) -> ActivationTransport:
    return SMTPTransport(settings) if settings.activation_mail_enabled else DisabledTransport()
