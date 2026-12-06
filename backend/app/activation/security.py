from hashlib import sha256
import hmac
import logging
from secrets import token_urlsafe
from time import time

from starlette.requests import Request

from app.auth.registration_limit import RegistrationLimiter
from app.core.config import Settings
from app.core.errors import ApiError

SUCCESS_PATH = "/activate/success"
COOKIE = "fittrack_activation_success"
COOKIE_TTL = 300
HEADERS = {
    "Cache-Control": "no-store",
    "Referrer-Policy": "no-referrer",
    "X-Content-Type-Options": "nosniff",
    "X-Frame-Options": "DENY",
    "Content-Security-Policy": (
        "default-src 'none'; style-src 'self'; script-src 'self'; "
        "base-uri 'none'; form-action 'self'; frame-ancestors 'none'"
    ),
}


class ActivationLimits:
    def __init__(self):
        # The bounded global windows also bound the number of per-key entries.
        self.read = RegistrationLimiter(per_peer=40, total=400, operation="activación")
        self.write = RegistrationLimiter(per_peer=20, total=200, operation="activación")
        self.token = RegistrationLimiter(per_peer=8, total=200, operation="activación")

    def check(self, request: Request, token_hash: str | None = None) -> None:
        if token_hash is not None:
            self.token.check(token_hash)
            return
        peer = request.client.host if request.client else "unknown-peer"
        forwarded = any(key in request.headers for key in ("forwarded", "x-forwarded-for"))
        limiter = self.read if request.method == "GET" else self.write
        limiter.check(peer, forwarded=forwarded)


limits = ActivationLimits()


def check_origin(request: Request, settings: Settings) -> None:
    origin = request.headers.get("origin")
    fetch_site = request.headers.get("sec-fetch-site")
    if (origin is not None and origin != settings.activation_public_origin) or (
        fetch_site is not None and fetch_site not in {"same-origin", "none"}
    ):
        raise ApiError(403, "ORIGIN_REJECTED", "El formulario debe enviarse desde FitTrack Gym.")


def signature(payload: str, settings: Settings) -> str:
    return hmac.new(
        settings.jwt_secret_key.get_secret_value().encode(),
        b"fittrack:p09:activation-success:v1:" + payload.encode("ascii"),
        sha256,
    ).hexdigest()


def issue_success(settings: Settings) -> str:
    payload = f"{int(time())}.{token_urlsafe(12)}"
    return f"{payload}.{signature(payload, settings)}"


def valid_success(value: str, settings: Settings) -> bool:
    if not value.isascii() or len(value) > 120:
        return False
    try:
        issued, nonce, mac = value.split(".")
        if not issued.isdecimal() or len(nonce) != 16 or len(mac) != 64:
            return False
        age = time() - int(issued)
        return 0 <= age < COOKIE_TTL and hmac.compare_digest(mac, signature(f"{issued}.{nonce}", settings))
    except ValueError:
        return False


def is_activation_path(path: str) -> bool:
    return path == "/activate" or path.startswith("/activate/")


class ActivationAccessFilter(logging.Filter):
    def filter(self, record: logging.LogRecord) -> bool:
        args = record.args
        if isinstance(args, tuple) and len(args) == 5 and isinstance(args[2], str):
            path, _, _ = args[2].partition("?")
            if is_activation_path(path):
                record.args = (*args[:2], path, *args[3:])
        return True


def install_access_filter() -> None:
    logger = logging.getLogger("uvicorn.access")
    if not any(isinstance(item, ActivationAccessFilter) for item in logger.filters):
        logger.addFilter(ActivationAccessFilter())
