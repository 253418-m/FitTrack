from fastapi import FastAPI
from app.coaching.router import router as coaching_router
from app.contact.router import router as contact_router

from app.auth.router import router as auth_router
from app.core.errors import install_error_handlers
from app.users.router import router as users_router

app = FastAPI(title="FitTrack API")
install_error_handlers(app)
app.include_router(auth_router)
app.include_router(users_router)
app.include_router(coaching_router)
app.include_router(contact_router)
from app.push.router import router as devices_router
app.include_router(devices_router)
from app.routines.router import router as routines_router
app.include_router(routines_router)
from app.habits.router import router as habits_router
app.include_router(habits_router)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
