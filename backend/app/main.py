from contextlib import asynccontextmanager

from fastapi import FastAPI, Request
from pydantic import ValidationError

from app.activation.router import router as activation_router, error_page
from app.activation.security import HEADERS, is_activation_path, install_access_filter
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
    install_access_filter()
    try:
        get_settings()
    except ValidationError as error:
        # Keep health and OpenAPI available only in an unconfigured process.
        missing = {(item["loc"], item["type"]) for item in error.errors(include_input=False)}
        if missing != {(("database_url",), "missing"), (("jwt_secret_key",), "missing")}:
            raise RuntimeError("Configuración de FitTrack inválida.") from None
    else:
        get_engine()
    yield


app = FastAPI(title="FitTrack API", lifespan=lifespan)
install_error_handlers(app)
for router in (auth_router, users_router, coaching_router, contact_router, devices_router, routines_router, habits_router, admin_router, activation_router):
    app.include_router(router)


@app.middleware("http")
async def activation_headers(request: Request, call_next):
    response = await call_next(request)
    if not is_activation_path(request.url.path):
        return response
    if response.status_code >= 400 and not response.headers.get("content-type", "").startswith("text/html"):
        return error_page(response.status_code, headers=HEADERS)
    response.headers.update(HEADERS | {
        "Referrer-Policy": response.headers.get("referrer-policy", HEADERS["Referrer-Policy"]),
    })
    return response


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
