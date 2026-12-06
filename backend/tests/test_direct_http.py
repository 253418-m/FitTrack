"""TCP Uvicorn validation using only invitation-owned fittrack_test fixtures."""
import socket
import threading
import time
import json
from urllib.request import Request, urlopen
from urllib.error import HTTPError
from contextlib import nullcontext
from types import SimpleNamespace
import uvicorn
from app.main import app
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym


def test_direct_tcp(gym):
    sock=socket.socket()
    sock.bind(("127.0.0.1",0))
    port=sock.getsockname()[1]
    server=uvicorn.Server(uvicorn.Config(app,log_level="critical",access_log=False))
    worker=threading.Thread(target=server.run,kwargs={"sockets":[sock]},daemon=True)
    worker.start()
    try:
        for _ in range(100):
            if server.started:break
            time.sleep(.02)
        assert server.started
        with nullcontext():
            def req(method,path,who="a",**kw):
                data=json.dumps(kw["json"]).encode() if "json" in kw else None
                request=Request(f"http://127.0.0.1:{port}/api/v1"+path,data=data,method=method,
                    headers={"Authorization":"Bearer "+gym[1][who]["access_token"],"Content-Type":"application/json"})
                try: response=urlopen(request,timeout=10)
                except HTTPError as error: response=error
                with response:
                    body=response.read()
                    return SimpleNamespace(status_code=response.code,json=lambda:json.loads(body))
            assert req("GET","/trainers").status_code==200
            assert req("GET","/coaching/capacity","t").status_code==200
            r=req("POST","/coaching/relationships",json={"trainer_id":gym[1]["t"]["user"]["id"]})
            assert r.status_code==201
            assert req("POST","/coaching/relationships/change",json={"trainer_id":gym[1]["u"]["user"]["id"],"expected_relationship_id":r.json()["id"]}).status_code==200
            assert req("POST","/coaching/requests").status_code==410
            from app.coaching.service import set_capacity
            from sqlalchemy.orm import Session
            from uuid import UUID
            with Session(gym[2]) as db:set_capacity(db,UUID(gym[1]["t"]["user"]["id"]),0);db.commit()
            assert req("POST","/coaching/relationships","b",json={"trainer_id":gym[1]["t"]["user"]["id"]}).status_code==409
            assert req("POST","/routines","u",json={"athlete_id":gym[1]["a"]["user"]["id"],"scheduled_date":"2026-12-02","name":"QA","muscle_group":"Pierna","level":"Libre","duration_minutes":10,"exercises":[{"name":"QA","sets":1,"repetitions":1,"position":0}]}).status_code==422
    finally:
        server.should_exit=True
        worker.join(timeout=10)
        sock.close()
