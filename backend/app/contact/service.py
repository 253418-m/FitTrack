from datetime import timedelta
from math import ceil

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.auth.dependencies import revalidate_session
from app.contact.limits import ContactLimitSettings, contact_settings
from app.contact.model import ContactMessage
from app.contact.schemas import ContactReceipt, ContactRequest
from app.core.errors import ApiError
from app.users.model import User, utc_now


def enforce_contact_limit(db: Session, sender: User, settings: ContactLimitSettings):
    # Serialize submissions for one account, including the subsequent insert.
    db.execute(select(User.id).where(User.id == sender.id).with_for_update()).scalar_one()
    revalidate_session(db)
    now = utc_now()
    waits = []
    for window, maximum in (
        (timedelta(minutes=10), settings.contact_limit_10_minutes),
        (timedelta(days=1), settings.contact_limit_24_hours),
    ):
        cutoff = db.scalars(
            select(ContactMessage.created_at)
            .where(ContactMessage.sender_id == sender.id, ContactMessage.created_at > now - window)
            .order_by(ContactMessage.created_at.desc())
            .offset(maximum - 1).limit(1)
        ).first()
        if cutoff is not None:
            waits.append(ceil((cutoff + window - now).total_seconds()))
    if waits:
        raise ApiError(429, "RATE_LIMITED", "Demasiados mensajes.", {"Retry-After": str(max(waits))})
    return now


def submit_contact(db: Session, sender: User, data: ContactRequest) -> ContactReceipt:
    settings = contact_settings()
    try:
        now = enforce_contact_limit(db, sender, settings)
        record = ContactMessage(
            sender_id=sender.id, sender_name=sender.name, sender_email=sender.email,
            subject=data.subject, message=data.message, created_at=now,
        )
        db.add(record)
        db.flush()
        receipt = ContactReceipt(id=record.id, created_at=record.created_at)
        db.commit()
    except Exception:
        db.rollback()
        raise
    return receipt
