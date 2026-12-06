from datetime import date
from uuid import UUID
from fastapi import APIRouter, Depends, Query, Response, Request
from app.core.errors import ApiError
from sqlalchemy.orm import Session
from app.db.session import get_db
from app.push.service import dispatch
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
    dispatch(db, "ROUTINE_ASSIGNED", result.athlete.id, result.id)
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

COMPLETION_CREATED_HEADER = "X-Routine-Completion-Created"


@router.post(
    "/{id}/complete",
    response_model=RoutineResponse,
    dependencies=[Depends(no_body)],
    responses={200: {"headers": {COMPLETION_CREATED_HEADER: {
        "description": "Whether this request created the completion.",
        "schema": {"type": "string", "enum": ["true", "false"]},
    }}}},
)
def complete(id: UUID, response: Response, user=Depends(athlete), db: Session=Depends(get_db)):
    result, created = s.complete(db, user.id, id)
    db.commit()
    response.headers[COMPLETION_CREATED_HEADER] = "true" if created else "false"
    return result

@router.put("/{id}/exercises/{exercise_id}/complete", response_model=RoutineResponse,
            dependencies=[Depends(no_body)], summary="Confirmar ejercicio; el último completa la rutina")
def complete_exercise(id: UUID, exercise_id: UUID, response: Response,
                      user=Depends(athlete), db: Session = Depends(get_db)):
    result, created = s.complete(db, user.id, id, exercise_id=exercise_id)
    db.commit()
    response.headers[COMPLETION_CREATED_HEADER] = "true" if created else "false"
    return result
