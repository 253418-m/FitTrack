"""Small HTML template renderer. Substitutions are escaped unless rendered internally."""

from functools import lru_cache
from html import escape
from pathlib import Path
from string import Template

ASSETS = Path(__file__).resolve().parent / "templates"


class HTML(str):
    """A trusted fragment produced by the renderer, not by request input."""


@lru_cache
def template(name: str) -> Template:
    return Template((ASSETS / (name + ".html")).read_text(encoding="utf-8"))


def render(name: str, **values) -> HTML:
    safe = {key: value if isinstance(value, HTML) else escape(str(value), quote=True)
            for key, value in values.items()}
    return HTML(template(name).substitute(safe))
