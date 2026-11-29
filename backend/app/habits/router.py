from datetime import date
from uuid import UUID
from fastapi import APIRouter, Depends, Query, Response
from sqlalchemy.orm import Session
from app.coaching.router import athlete
from app.db.session import get_db
from app.habits import service as s
from app.habits.schemas import ManualInput, StepsInput, DailyResponse, Summary

router = APIRouter(prefix="/api/v1/habits", tags=["habits"])

@router.get("/history", response_model=Summary)
def history(start: date | None = Query(None, alias="from"), end: date | None = Query(None, alias="to"),
            user=Depends(athlete), db: Session=Depends(get_db)):
    return s.summary(db,user.id,start,end)

@router.get("/daily/{date}", response_model=DailyResponse)
def daily(date:date, user=Depends(athlete), db:Session=Depends(get_db)):
    return s.read(db,user.id,date)

@router.put("/daily/{date}", response_model=DailyResponse)
def manual(date:date, data:ManualInput, response:Response, user=Depends(athlete), db:Session=Depends(get_db)):
    result=s.mutate(db,user.id,date,data.expected_id,data.expected_revision,data)
    db.commit()
    response.status_code=201 if data.expected_id is None else 200
    return result

@router.put("/daily/{date}/steps", response_model=DailyResponse)
def steps(date:date, data:StepsInput, response:Response, user=Depends(athlete), db:Session=Depends(get_db)):
    result=s.mutate(db,user.id,date,data.expected_id,data.expected_revision,data,steps=True)
    db.commit()
    response.status_code=201 if data.expected_id is None else 200
    return result

@router.delete("/daily/{date}", status_code=204)
def reset(date:date, expected_id:UUID, expected_revision:int=Query(...,ge=1),
          user=Depends(athlete), db:Session=Depends(get_db)):
    s.mutate(db,user.id,date,expected_id,expected_revision,remove=True)
    db.commit()
    return Response(status_code=204)
