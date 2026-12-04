from typing import Literal
from uuid import UUID, uuid4

from fastapi import APIRouter, Depends, Response
from pydantic import BaseModel, ConfigDict, Field
from sqlalchemy import delete, or_
from sqlalchemy.dialects.postgresql import insert
from sqlalchemy.exc import IntegrityError
from sqlalchemy.orm import Session

from app.auth.dependencies import require_roles, revalidate_session
from app.core.errors import ApiError
from app.db.session import get_db
from app.push.model import Device
from app.users.model import User, UserRole, utc_now

router = APIRouter(prefix="/api/v1/devices", tags=["devices"])
member = require_roles(UserRole.ATHLETE, UserRole.TRAINER)


class DeviceInput(BaseModel):
    model_config = ConfigDict(extra="forbid")
    fcm_token: str = Field(min_length=1, max_length=1024, pattern=r"^[!-~]+$")
    platform: Literal["ANDROID"]


class DeviceReceipt(BaseModel):
    installation_id: UUID


@router.put("/{installation_id}", response_model=DeviceReceipt)
def register(installation_id: UUID, data: DeviceInput,
             user: User = Depends(member), db: Session = Depends(get_db)):
    revalidate_session(db, lock_user=True)
    now = utc_now()
    values = dict(user_id=user.id, token=data.fcm_token, platform=data.platform,
                  generation=uuid4(), updated_at=now)
    statement = insert(Device).values(installation_id=installation_id, created_at=now, **values)
    try:
        result = db.execute(statement.on_conflict_do_update(
            index_elements=[Device.installation_id], set_=values,
            where=or_(Device.user_id == statement.excluded.user_id,
                      Device.token == statement.excluded.token),
        ).returning(Device.installation_id)).scalar_one_or_none()
        if result is None:
            db.rollback()
            raise ApiError(409, "DEVICE_CONFLICT", "No se pudo asociar la instalación.")
        db.commit()
    except IntegrityError as exc:
        db.rollback()
        if getattr(getattr(exc.orig, "diag", None), "constraint_name", None) == "push_devices_token_key":
            raise ApiError(409, "DEVICE_CONFLICT", "El registro pertenece a otra instalación.") from None
        raise
    return DeviceReceipt(installation_id=installation_id)


@router.delete("/{installation_id}", status_code=204)
def unlink(installation_id: UUID, user: User = Depends(member), db: Session = Depends(get_db)):
    revalidate_session(db, lock_user=True)
    result = db.execute(delete(Device).where(
        Device.installation_id == installation_id, Device.user_id == user.id
    ))
    if not result.rowcount:
        raise ApiError(404, "DEVICE_NOT_FOUND", "Instalación no disponible.")
    db.commit()
    return Response(status_code=204)
