"""Real TCP transport, isolated PostgreSQL fixtures."""
import json
import socket
import threading
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError
import uvicorn
from app.main import app
from tests.test_auth_postgres import database, api
from tests.test_coaching_postgres import gym
from tests.test_routines_postgres import assigned, body


def test_reviews_tcp(assigned):
    g,rel=assigned
    sock=socket.socket();sock.bind(("127.0.0.1",0))
    port=sock.getsockname()[1]
    server=uvicorn.Server(uvicorn.Config(app,log_level="critical",access_log=False))
    worker=threading.Thread(target=server.run,kwargs={"sockets":[sock]},daemon=True)
    worker.start()
    try:
        for _ in range(100):
            if server.started:break
            time.sleep(.02)
        assert server.started
        def req(method,path,who="a",data=None):
            request=Request(f"http://127.0.0.1:{port}/api/v1"+path,
                data=json.dumps(data).encode() if data is not None else None,method=method,
                headers={"Authorization":"Bearer "+g[1][who]["access_token"],"Content-Type":"application/json"})
            try:result=urlopen(request,timeout=10)
            except HTTPError as error:result=error
            with result:return result.code,json.loads(result.read())
        assert req("POST","/coaching/relationships/"+rel["id"]+"/end")[0]==200
        status,rel=req("POST","/coaching/relationships",data={"trainer_id":rel["trainer"]["id"]})
        assert status==201
        p="/trainers/"+rel["trainer"]["id"]+"/reviews"
        assert req("PUT",p+"/me",data={"rating":5})[0]==403
        status,r=req("POST","/routines","t",body(g));assert status==201
        assert req("POST","/routines/"+r["id"]+"/complete")[0]==200
        assert req("GET",p+"/me")[1]["eligible"]
        status,first=req("PUT",p+"/me",data={"rating":5});assert status==200
        status,edited=req("PUT",p+"/me",data={"rating":4});assert status==200
        assert first["id"]==edited["id"]
        status,profile=req("GET","/trainers/"+rel["trainer"]["id"])
        assert profile["rating_average"]==4 and profile["review_count"]==1
        assert req("GET","/trainers/me/reviews","t")[0]==200
        assert req("PUT",p+"/me",data={"rating":True})[0]==422
        assert req("PUT",p+"/me","t",{"rating":3})[0]==403
        assert req("POST","/coaching/relationships/"+rel["id"]+"/end")[0]==200
        assert req("GET",p+"/me")[1]["review"]["id"]==first["id"]
        assert req("PUT",p+"/me",data={"rating":2})[0]==403
    finally:
        server.should_exit=True;worker.join(timeout=10);sock.close()
