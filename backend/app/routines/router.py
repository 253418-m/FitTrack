from datetime import date
from uuid import UUID
from fastapi import APIRouter, Depends, Query, Response, Request
from app.core.errors import ApiError
from sqlalchemy.orm import Session
from app.db.session import get_db
from app.coaching.router import athlete, coach, participant
from app.routines import service as s
from app.routines.schemas import CreateRoutine, UpdateRoutine, RoutineResponse

router = APIRouter(prefix="/api/v1/routines", tags=["routines"])

@router.get("", response_model=list[RoutineResponse])
def listing(scheduled_date: date | None = None, athlete_id: UUID | None = None, user=Depends(participant), db:Session=Depends(get_db)):
    return s.listing(db,user,scheduled_date,athlete_id)

@router.get("/{id}", response_model=RoutineResponse)
def detail(id:UUID, user=Depends(participant), db:Session=Depends(get_db)):
    return s.response(db,*s.get(db,user,id))

@router.post("", response_model=RoutineResponse, status_code=201)
def create(data:CreateRoutine, user=Depends(coach), db:Session=Depends(get_db)):
    result=s.create(db,user.id,data)
    db.commit()
    # Future ROUTINE_ASSIGNED dispatch belongs after this commit; no FCM/outbox yet.
    return result

@router.put("/{id}", response_model=RoutineResponse)
def update(id:UUID, data:UpdateRoutine, user=Depends(coach), db:Session=Depends(get_db)):
    result=s.mutate(db,user.id,id,data.expected_revision,data)
    db.commit()
    return result

@router.delete("/{id}", status_code=204)
def remove(id:UUID, expected_revision:int=Query(...,ge=1), user=Depends(coach), db:Session=Depends(get_db)):
    s.mutate(db,user.id,id,expected_revision)
    db.commit()
    return Response(status_code=204)

async def no_body(request:Request):
    if await request.body():
        raise ApiError(422, "VALIDATION_ERROR", "Esta operación no admite cuerpo.")

@router.post("/{id}/complete", response_model=RoutineResponse, dependencies=[Depends(no_body)])
def complete(id:UUID, user=Depends(athlete), db:Session=Depends(get_db)):
    result=s.complete(db,user.id,id)
    db.commit()
    return result
