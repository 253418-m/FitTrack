import re
from urllib.parse import parse_qsl

from fastapi import APIRouter, Depends, Request
from fastapi.routing import APIRoute
from pydantic import ValidationError
from sqlalchemy.exc import SQLAlchemyError
from sqlalchemy.orm import Session
from starlette.responses import FileResponse, HTMLResponse, RedirectResponse

from app.activation import security, service
from app.activation.templates import ASSETS, render
from app.core.config import Settings, get_settings
from app.core.errors import ApiError
from app.db.session import get_db

class ActivationRoute(APIRoute):
    def get_route_handler(self):
        handler = super().get_route_handler()

        async def handle(request):
            try:
                return await handler(request)
            except (service.InvalidLink, ApiError, SQLAlchemyError, RuntimeError, ValidationError) as exc:
                return activation_exception_response(exc)

        return handle


router = APIRouter(tags=["activation"], route_class=ActivationRoute)
FIELDS = {"token", "username", "password", "password_confirmation"}
MAX_FORM_BYTES = 4096
USERNAME = re.compile(r"[a-z0-9._]{3,30}", re.ASCII)


def page(title, content, status=200, headers=None):
    return HTMLResponse(
        render("page", title=title, content=content),
        status_code=status, headers=headers,
    )


def error_page(status, message=None, headers=None):
    default = {
        404: "Solicita al gimnasio un enlace nuevo si todavía necesitas activar tu cuenta.",
        422: "Revisa los datos del formulario y vuelve a intentarlo.",
        429: "Espera un momento y vuelve a intentarlo.",
        503: "El servicio no está disponible por el momento. Vuelve a intentarlo.",
    }
    title = "Enlace no disponible" if status == 404 else "No pudimos continuar"
    icon = render("warning-icon") if status == 404 else ""
    content = render("message", title=title, message=message or default.get(status, default[503]), icon=icon)
    return page(title, content, status=status, headers=headers)


def form_page(email, token, *, username="", message="", status=200):
    alert = render("alert", message=message) if message else ""
    return page("Activa tu cuenta", render(
        "form", email=email, token=token, username=username, alert=alert,
    ), status=status, headers={"Referrer-Policy": "origin"})


async def read_form(request: Request) -> dict[str, str]:
    media = request.headers.get("content-type", "").split(";", 1)[0].strip().lower()
    length = request.headers.get("content-length")
    if media != "application/x-www-form-urlencoded" or (
        length is not None and (len(length) > 10 or not length.isdecimal() or int(length) > MAX_FORM_BYTES)
    ):
        raise ApiError(422, "VALIDATION_ERROR", "El formulario no es válido.")
    body = bytearray()
    async for chunk in request.stream():
        if len(body) + len(chunk) > MAX_FORM_BYTES:
            raise ApiError(422, "VALIDATION_ERROR", "El formulario es demasiado grande.")
        body.extend(chunk)
    try:
        pairs = parse_qsl(body.decode("utf-8"), strict_parsing=True, max_num_fields=4,
                          errors="strict", keep_blank_values=True)
    except ValueError:
        raise ApiError(422, "VALIDATION_ERROR", "El formulario no es válido.") from None
    form = dict(pairs)
    if len(pairs) != len(FIELDS) or form.keys() != FIELDS:
        raise ApiError(422, "VALIDATION_ERROR", "El formulario contiene campos inválidos.")
    return form


def ready(request: Request, settings: Settings) -> None:
    origin = settings.activation_public_origin
    if not origin or request.url.scheme != origin.split(":", 1)[0]:
        raise ApiError(503, "SERVICE_UNAVAILABLE", "La activación no está disponible en este entorno.")


HTML_ERRORS = {code: {"content": {"text/html": {}}} for code in (404, 429, 503)}


@router.get("/activate", response_class=HTMLResponse, responses=HTML_ERRORS, openapi_extra={
    "parameters": [{"name": "token", "in": "query", "required": True, "schema": {"type": "string"}}],
})
def view_form(request: Request, settings: Settings = Depends(get_settings), db: Session = Depends(get_db)):
    ready(request, settings)
    security.limits.check(request)
    tokens = request.query_params.getlist("token")
    if len(tokens) != 1:
        raise service.InvalidLink()
    target = service.eligible_link(db, service.digest(tokens[0]))
    return form_page(target.email, tokens[0])


def check_form(form):
    username = form["username"].strip().lower()
    if not USERNAME.fullmatch(username):
        return username[:30], "Usa entre 3 y 30 letras, números, puntos o guiones bajos."
    if not 8 <= len(form["password"]) <= 128:
        return username, "La contraseña debe tener entre 8 y 128 caracteres."
    if form["password"] != form["password_confirmation"]:
        return username, "Las contraseñas no coinciden."
    return username, ""


async def checked_form(request: Request, settings: Settings = Depends(get_settings)):
    ready(request, settings)
    security.limits.check(request)
    security.check_origin(request, settings)
    return await read_form(request)


@router.post("/activate", status_code=303, response_class=RedirectResponse,
             responses=HTML_ERRORS | {code: {"content": {"text/html": {}}} for code in (403, 409, 422)},
             openapi_extra={"requestBody": {"required": True, "content": {
                 "application/x-www-form-urlencoded": {"schema": {
                     "type": "object", "properties": {key: {"type": "string"} for key in sorted(FIELDS)},
                     "additionalProperties": False, "required": sorted(FIELDS),
                 }},
             }}})
def submit_form(request: Request, form: dict = Depends(checked_form),
                settings: Settings = Depends(get_settings), db: Session = Depends(get_db)):
    token_hash = service.digest(form["token"])
    security.limits.check(request, token_hash)
    target = service.eligible_link(db, token_hash)
    username, message = check_form(form)
    if message:
        # Invalid usernames can contain arbitrary text. Only repopulate normalized valid values.
        return form_page(target.email, form["token"], username=username if USERNAME.fullmatch(username) else "",
                         message=message, status=422)
    try:
        service.activate(db, token_hash, username, form["password"])
    except service.UsernameUnavailable:
        return form_page(target.email, form["token"], username=username,
                         message="Ese nombre de usuario ya está ocupado.", status=409)
    response = RedirectResponse(security.SUCCESS_PATH, status_code=303)
    response.set_cookie(
        security.COOKIE, security.issue_success(settings), max_age=security.COOKIE_TTL,
        path=security.SUCCESS_PATH, httponly=True, samesite="lax",
        secure=settings.activation_public_origin.startswith("https://"),
    )
    return response


@router.get(security.SUCCESS_PATH, response_class=HTMLResponse, responses=HTML_ERRORS)
def success(request: Request, settings: Settings = Depends(get_settings)):
    ready(request, settings)
    security.limits.check(request)
    if not security.valid_success(request.cookies.get(security.COOKIE, ""), settings):
        return error_page(404)
    response = page("Cuenta activada", render(
        "message", title="Cuenta activada", message="Ya puedes iniciar sesión desde la aplicación Android de FitTrack Gym.",
        icon=render("success-icon"),
    ))
    response.delete_cookie(
        security.COOKIE, path=security.SUCCESS_PATH, httponly=True, samesite="lax",
        secure=settings.activation_public_origin.startswith("https://"),
    )
    return response


@router.get("/activate/assets/{name}", include_in_schema=False)
def asset(name: str):
    media = {"activation.css": "text/css", "activation.js": "text/javascript"}
    if name not in media:
        return error_page(404)
    return FileResponse(ASSETS / name, media_type=media[name])


def activation_exception_response(exc: Exception):
    if isinstance(exc, service.InvalidLink):
        return error_page(404)
    if isinstance(exc, ApiError):
        return error_page(exc.status_code, exc.message, exc.headers)
    if isinstance(exc, SQLAlchemyError):
        return error_page(503)
    return error_page(503)
