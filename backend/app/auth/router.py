from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.auth.registration_limit import limit_login
from app.auth.schemas import LoginRequest, SessionResponse
from app.auth.service import login
from app.core.config import Settings, get_settings
from app.core.errors import ApiError
from app.db.session import get_db

router = APIRouter(prefix="/api/v1/auth", tags=["auth"])


@router.post(
    "/register",
    status_code=410,
    deprecated=True,
    summary="Registro público retirado",
    responses={410: {
        "description": "FEATURE_RETIRED",
        "content": {"application/json": {"example": {"error": {
            "code": "FEATURE_RETIRED", "message": "El registro público ya no está disponible.", "details": [],
        }}}},
    }},
)
async def retired_public_registration() -> None:
    raise ApiError(410, "FEATURE_RETIRED", "El registro público ya no está disponible.")


@router.post("/login", response_model=SessionResponse, dependencies=[Depends(limit_login)])
def login_user(
    data: LoginRequest,
    db: Session = Depends(get_db),
    settings: Settings = Depends(get_settings),
) -> SessionResponse:
    return login(db, data, settings)
