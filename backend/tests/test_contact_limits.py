from concurrent.futures import ThreadPoolExecutor
from datetime import timedelta
from sqlalchemy import select
from sqlalchemy.orm import Session
from app.contact.model import ContactMessage
from app.contact.limits import ContactLimitSettings
from tests.test_contact_postgres import PATH, VALID, api, authorization, database, sender


def test_contact_limit_is_atomic(sender):
    client, engine, create = sender
    account = create()
    with ThreadPoolExecutor(max_workers=8) as pool:
        results = list(pool.map(lambda _: client.post(PATH, json=VALID, headers=authorization(account)), range(8)))
    assert sorted(r.status_code for r in results) == [201] * 5 + [429] * 3
    assert all(1 <= int(r.headers["Retry-After"]) <= 600 for r in results if r.status_code == 429)
    with Session(engine) as db:
        assert len(list(db.scalars(select(ContactMessage)))) == 5


def test_daily_window_applies_after_short_window_expired(sender, monkeypatch):
    from app.contact import service
    from app.contact.model import ContactMessage
    client, engine, create = sender
    account = create()
    monkeypatch.setattr(service, "contact_settings", lambda: ContactLimitSettings(
        _env_file=None, contact_limit_10_minutes=5, contact_limit_24_hours=2
    ))
    for _ in range(2):
        assert client.post(PATH, json=VALID, headers=authorization(account)).status_code == 201
    with Session(engine) as db:
        for row in db.scalars(select(ContactMessage)):
            row.created_at -= timedelta(hours=1)
        db.commit()
    response = client.post(PATH, json=VALID, headers=authorization(account))
    assert response.status_code == 429
    assert int(response.headers["Retry-After"]) > 600
