from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session

from app.auth.dependencies import require_roles
from app.contact.schemas import ContactErrorResponse, ContactReceipt, ContactRequest
from app.contact.service import submit_contact
from app.db.session import get_db
from app.users.model import User, UserRole

router = APIRouter(prefix="/api/v1/contact", tags=["contact"])
contact_sender = require_roles(UserRole.ATHLETE, UserRole.TRAINER, UserRole.ADMIN)


@router.post(
    "",
    status_code=201,
    response_model=ContactReceipt,
    summary="Store a contact message from the authenticated account",
    response_description="Message committed to the database",
    responses={
        401: {
            "description": "Authentication missing, expired, invalid or inactive",
            "model": ContactErrorResponse,
            "headers": {"WWW-Authenticate": {"schema": {"type": "string", "example": "Bearer"}}},
        },
        403: {"description": "Authenticated account does not have an allowed role", "model": ContactErrorResponse},
        422: {"description": "Invalid request (VALIDATION_ERROR)", "model": ContactErrorResponse},
        429: {"description": "Account contact limit reached", "model": ContactErrorResponse,
              "headers": {"Retry-After": {"schema": {"type": "integer"}}}},
        500: {"description": "Unexpected server error (INTERNAL_ERROR)", "model": ContactErrorResponse},
        503: {"description": "Storage temporarily unavailable (SERVICE_UNAVAILABLE)", "model": ContactErrorResponse},
    },
)
def create_contact(
    data: ContactRequest,
    sender: User = Depends(contact_sender),
    db: Session = Depends(get_db),
) -> ContactReceipt:
    return submit_contact(db, sender, data)
