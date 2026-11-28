from uuid import UUID
from fastapi import APIRouter, Depends, Query
from sqlalchemy import select
from sqlalchemy.orm import Session
from app.auth.dependencies import require_roles, get_current_user
from app.db.session import get_db
from app.users.model import User, UserRole
from app.core.errors import ApiError
from app.coaching import service as s
from app.coaching.model import TrainerRequest, TrainerAthlete
from app.coaching.schemas import PublicMember, RequestInput, RequestResponse, RelationshipResponse, CurrentCoaching

router = APIRouter(prefix="/api/v1", tags=["coaching"])


def member_dependency(*roles):
    dependency = require_roles(*roles)
    def check(user: User = Depends(dependency), db: Session = Depends(get_db)):
        return s.authorized(db, user.id)
    return check


athlete = member_dependency(UserRole.ATHLETE)
coach = member_dependency(UserRole.TRAINER)
participant = member_dependency(UserRole.ATHLETE, UserRole.TRAINER)


@router.get("/trainers", response_model=list[PublicMember])
def trainers(query: str | None = Query(None, max_length=100), user=Depends(athlete), db: Session = Depends(get_db)):
    return s.catalog(db, query)


@router.get("/trainers/{trainer_id}", response_model=PublicMember)
def trainer_profile(trainer_id: UUID, user=Depends(athlete), db: Session = Depends(get_db)):
    return s.trainer(db, trainer_id)


@router.post("/coaching/requests", response_model=RequestResponse, status_code=201)
def create(data: RequestInput, user=Depends(athlete), db: Session = Depends(get_db)):
    result = s.create_request(db, user.id, data.trainer_id)
    db.commit()
    return result


def requests(db, user, received):
    column = TrainerRequest.trainer_id if received else TrainerRequest.athlete_id
    return [s.request_response(db, item) for item in db.scalars(select(TrainerRequest).where(column == user.id)
        .order_by(TrainerRequest.created_at.desc(), TrainerRequest.id))]


@router.get("/coaching/requests/sent", response_model=list[RequestResponse])
def sent(user=Depends(athlete), db: Session = Depends(get_db)):
    return requests(db, user, False)


@router.get("/coaching/requests/received", response_model=list[RequestResponse])
def received(user=Depends(coach), db: Session = Depends(get_db)):
    return requests(db, user, True)


def resolve(db, user, request_id, status):
    result = s.resolve_request(db, user.id, request_id, status)
    db.commit()
    return result


@router.post("/coaching/requests/{id}/accept", response_model=RequestResponse)
def accept(id: UUID, user=Depends(coach), db: Session = Depends(get_db)):
    return resolve(db, user, id, "ACCEPTED")


@router.post("/coaching/requests/{id}/reject", response_model=RequestResponse)
def reject(id: UUID, user=Depends(coach), db: Session = Depends(get_db)):
    return resolve(db, user, id, "REJECTED")


@router.post("/coaching/requests/{id}/cancel", response_model=RequestResponse)
def cancel(id: UUID, user=Depends(athlete), db: Session = Depends(get_db)):
    return resolve(db, user, id, "CANCELLED")


@router.get("/coaching/me", response_model=CurrentCoaching)
def me(user=Depends(athlete), db: Session = Depends(get_db)):
    item = s.active(db, user.id)
    return CurrentCoaching(relationship=s.relationship_response(db, item) if item else None)


@router.get("/coaching/athletes", response_model=list[RelationshipResponse])
def athletes(user=Depends(coach), db: Session = Depends(get_db)):
    return [s.relationship_response(db, item) for item in db.scalars(select(TrainerAthlete).where(
        TrainerAthlete.trainer_id == user.id, TrainerAthlete.ended_at.is_(None))
        .order_by(TrainerAthlete.started_at, TrainerAthlete.id))]


@router.get("/coaching/athletes/{athlete_id}", response_model=RelationshipResponse)
def athlete_profile(athlete_id: UUID, user=Depends(coach), db: Session = Depends(get_db)):
    item = s.active(db, athlete_id)
    if item is None or item.trainer_id != user.id:
        raise ApiError(404, "ATHLETE_NOT_FOUND", "Atleta no disponible.")
    return s.relationship_response(db, item)


@router.post("/coaching/relationships/{id}/end", response_model=RelationshipResponse)
def end(id: UUID, user=Depends(participant), db: Session = Depends(get_db)):
    result = s.end_relationship(db, user.id, id)
    db.commit()
    return result
