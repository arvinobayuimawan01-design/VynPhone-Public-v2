
import os
import json
import urllib.request
import urllib.error

from fastapi import FastAPI, HTTPException

app = FastAPI(title="VynPhone Cloud Engine")

SPAWNDROID_API = "https://app.spawndroid.io/api"
APP_SLUG = "vynphone"


def spawndroid_request(path, method="GET"):
    api_key = os.getenv("SPAWNDROID_API_KEY")

    if not api_key:
        raise HTTPException(
            status_code=503,
            detail="SPAWNDROID_API_KEY belum dipasang."
        )

    request = urllib.request.Request(
        f"{SPAWNDROID_API}{path}",
        headers={
            "Authorization": f"Bearer {api_key}",
            "Accept": "application/json"
        },
        method=method
    )

    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            data = response.read().decode("utf-8")
            return json.loads(data) if data else {}

    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise HTTPException(status_code=error.code, detail=detail)

    except Exception as error:
        raise HTTPException(status_code=502, detail=str(error))


@app.get("/")
def home():
    return {"app": "VynPhone Cloud Engine", "status": "online"}


@app.get("/health")
def health():
    return {"status": "healthy"}


@app.get("/v1/spawndroid/apps")
def list_apps():
    return spawndroid_request("/apps")


@app.post("/v1/cloudphones/{phone_id}/start")
def start_phone(phone_id: str):
    result = spawndroid_request(
        f"/apps/{APP_SLUG}/stream",
        method="POST"
    )

    return {
        "phone_id": phone_id,
        "status": "started",
        "spawndroid": result
    }


@app.post("/v1/cloudphones/{phone_id}/stop")
def stop_phone(phone_id: str):
    session = spawndroid_request(
        f"/apps/{APP_SLUG}/session"
    )

    if isinstance(session, dict):
        session_id = session.get("id") or session.get("sessionId")
    else:
        session_id = None

    if not session_id:
        raise HTTPException(
            status_code=404,
            detail="Active SpawnDroid session tidak ditemukan."
        )

    result = spawndroid_request(
        f"/sessions/{session_id}",
        method="DELETE"
    )

    return {
        "phone_id": phone_id,
        "status": "stopped",
        "spawndroid": result
    }
