from dataclasses import dataclass
from typing import Literal, Protocol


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


def get_activation_transport() -> ActivationTransport:
    return DisabledTransport()
