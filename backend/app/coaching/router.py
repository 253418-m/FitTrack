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
from app.coaching.schemas import PublicMember, RequestInput, RequestResponse, RelationshipResponse, CurrentCoaching, TrainerProfile, CapacityResponse, ChangeInput

router = APIRouter(prefix="/api/v1", tags=["coaching"])


def member_dependency(*roles):
    dependency = require_roles(*roles)
    def check(user: User = Depends(dependency), db: Session = Depends(get_db)):
        return s.authorized(db, user.id)
    return check


athlete = member_dependency(UserRole.ATHLETE)
coach = member_dependency(UserRole.TRAINER)
participant = member_dependency(UserRole.ATHLETE, UserRole.TRAINER)


@router.get("/trainers", response_model=list[TrainerProfile])
def trainers(available_only: bool = False, sort: str = Query("name", pattern="^(name|rating)$"), query: str | None = Query(None, max_length=100), user=Depends(athlete), db: Session = Depends(get_db)):
    return s.profiles(db, query, available_only, sort)


@router.get("/trainers/{trainer_id}", response_model=TrainerProfile)
def trainer_profile(trainer_id: UUID, user=Depends(athlete), db: Session = Depends(get_db)):
    return s.profile(db, trainer_id)



def retired():
    raise ApiError(410,"FEATURE_RETIRED","Actualiza la aplicación para continuar.")

@router.post("/coaching/requests")
def create(user=Depends(athlete)):
    retired()

@router.get("/coaching/requests/sent")
def sent(user=Depends(athlete)):
    retired()

@router.get("/coaching/requests/received")
def received(user=Depends(coach)):
    retired()

@router.post("/coaching/requests/{id}/accept")
@router.post("/coaching/requests/{id}/reject")
def resolve(id: UUID,user=Depends(coach)):
    retired()

@router.post("/coaching/requests/{id}/cancel")
def cancel(id: UUID,user=Depends(athlete)):
    retired()

@router.get("/coaching/capacity",response_model=CapacityResponse)
def capacity(user=Depends(coach),db: Session=Depends(get_db)):
    return s.capacity(db,user.id)

@router.post("/coaching/relationships",response_model=RelationshipResponse,status_code=201)
def assign(data: RequestInput,user=Depends(athlete),db: Session=Depends(get_db)):
    result=s.assign(db,user.id,data.trainer_id)
    db.commit()
    return result

@router.post("/coaching/relationships/change",response_model=RelationshipResponse)
def change(data: ChangeInput,user=Depends(athlete),db: Session=Depends(get_db)):
    result=s.assign(db,user.id,data.trainer_id,data.expected_relationship_id)
    db.commit()
    return result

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
def end(id: UUID, user=Depends(athlete), db: Session = Depends(get_db)):
    result = s.end_relationship(db, user.id, id)
    db.commit()
    return result
