from collections import Counter, deque
from collections.abc import Callable
from math import ceil
from threading import Lock
from time import monotonic

from fastapi import Depends, Request

from app.core.errors import ApiError


class RegistrationLimiter:
    def __init__(
        self, clock: Callable[[], float] = monotonic, *, per_peer: int = 12,
        total: int = 240, window_seconds: int = 60,
        operation: str = "registro",
    ) -> None:
        self.clock = clock
        self.per_peer = per_peer
        self.total = total
        self.operation = operation
        self.window_seconds = window_seconds
        self.lock = Lock()
        self.attempts: deque[tuple[float, tuple[str, ...]]] = deque()
        self.counts: Counter[str] = Counter()

    def check(self, peer: str, *, forwarded: bool = False) -> None:
        keys = (peer, "forwarded-requests") if forwarded else (peer,)
        with self.lock:
            now = self.clock()
            while self.attempts and self.attempts[0][0] <= now - self.window_seconds:
                _, expired_keys = self.attempts.popleft()
                for key in expired_keys:
                    self.counts[key] -= 1
                    if not self.counts[key]:
                        del self.counts[key]

            deadlines = []
            if len(self.attempts) >= self.total:
                deadlines.append(self.attempts[0][0])
            for key in keys:
                if self.counts[key] >= self.per_peer:
                    deadlines.append(next(at for at, entry_keys in self.attempts if key in entry_keys))
            if deadlines:
                retry_after = max(1, ceil(max(deadlines) + self.window_seconds - now))
                raise ApiError(
                    429, "RATE_LIMITED", f"Demasiados intentos de {self.operation}. Intenta de nuevo más tarde.",
                    {"Retry-After": str(retry_after)},
                )
            self.attempts.append((now, keys))
            self.counts.update(keys)


_registration_limiter = RegistrationLimiter()
_login_limiter = RegistrationLimiter(per_peer=60, total=600, operation="inicio de sesión")


def limit_login(request: Request) -> None:
    peer = request.client.host if request.client else "unknown-peer"
    _login_limiter.check(peer, forwarded="x-forwarded-for" in request.headers or "forwarded" in request.headers)


def get_registration_limiter() -> RegistrationLimiter:
    return _registration_limiter


def limit_registration(request: Request, limiter: RegistrationLimiter = Depends(get_registration_limiter)) -> None:
    # Even if a proxy adapter rewrites request.client, forwarded headers cannot mint buckets.
    peer = request.client.host if request.client else "unknown-peer"
    forwarded = "x-forwarded-for" in request.headers or "forwarded" in request.headers
    limiter.check(peer, forwarded=forwarded)
