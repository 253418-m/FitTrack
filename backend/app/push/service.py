import logging
from threading import Lock
from time import monotonic
from typing import Literal, Protocol
from uuid import UUID

from sqlalchemy import delete, select
from sqlalchemy.orm import Session

from app.core.config import get_settings
from app.push.model import Device

logger = logging.getLogger(__name__)
Event = Literal["ROUTINE_ASSIGNED", "COACHING_ASSIGNED", "COACHING_CHANGED"]


class InvalidRegistration(Exception):
    pass


class Sender(Protocol):
    def send(self, token: str, payload: dict[str, str]) -> None: ...


class FirebaseSender:
    def __init__(self):
        self._lock = Lock()
        self._app = None

    def send(self, token: str, payload: dict[str, str]) -> None:
        import firebase_admin
        from firebase_admin import messaging

        with self._lock:
            if self._app is None:
                self._app = firebase_admin.initialize_app(
                    options={"httpTimeout": 3}, name="fittrack-push"
                )
        try:
            messaging.send(messaging.Message(data=payload, token=token), app=self._app)
        except messaging.UnregisteredError:
            raise InvalidRegistration from None


_firebase = FirebaseSender()


def dispatch(db: Session, event: Event, recipient: UUID, resource: UUID,
             *, sender: Sender | None = None) -> None:
    """Best-effort data delivery after the business transaction has committed."""
    try:
        if sender is None:
            if not get_settings().fcm_enabled:
                return
            sender = _firebase
        payload = {
            "event_type": event,
            "event_id": f"{event}:{resource}",
            "destination": "ROUTINES" if event == "ROUTINE_ASSIGNED" else "ATHLETES",
            "recipient_id": str(recipient),
            "resource_id": str(resource),
        }
        devices = db.execute(select(Device.installation_id, Device.token, Device.generation)
                             .where(Device.user_id == recipient)).all()
        db.rollback()  # Release the read transaction before calling Firebase.
        deadline = monotonic() + 5
        for installation, token, generation in devices:
            if monotonic() >= deadline:
                logger.warning("Push dispatch time budget reached")
                break
            try:
                sender.send(token, payload)
            except InvalidRegistration:
                db.execute(delete(Device).where(
                    Device.installation_id == installation, Device.generation == generation
                ))
                db.commit()
            except Exception:
                logger.warning("Push provider send failed")
    except Exception:
        db.rollback()
        logger.warning("Push dispatch failed")
