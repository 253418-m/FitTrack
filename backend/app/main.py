from contextlib import asynccontextmanager

from fastapi import FastAPI
from pydantic import ValidationError

from app.admin.router import router as admin_router
from app.auth.router import router as auth_router
from app.coaching.router import router as coaching_router
from app.contact.router import router as contact_router
from app.core.config import get_settings
from app.core.errors import install_error_handlers
from app.db.session import get_engine
from app.habits.router import router as habits_router
from app.push.router import router as devices_router
from app.routines.router import router as routines_router
from app.users.router import router as users_router


@asynccontextmanager
async def lifespan(_app):
    try:
        get_settings()
    except ValidationError:
        # An unconfigured process can serve health and OpenAPI, without database access.
        pass
    else:
        get_engine()
    yield


app = FastAPI(title="FitTrack API", lifespan=lifespan)
install_error_handlers(app)
for router in (auth_router, users_router, coaching_router, contact_router, devices_router, routines_router, habits_router, admin_router):
    app.include_router(router)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
