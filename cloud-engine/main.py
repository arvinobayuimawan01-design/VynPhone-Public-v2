
import os
import json
import urllib.request
import urllib.error

from fastapi import FastAPI, HTTPException

app = FastAPI(title="VynPhone Cloud Engine")

SPAWNDROID_API = "https://app.spawndroid.io/api"


def spawndroid_request(path):
    api_key = os.getenv("SPAWNDROID_API_KEY")

    if not api_key:
        raise HTTPException(
            status_code=503,
            detail="SPAWNDROID_API_KEY belum dipasang di Railway."
        )

    request = urllib.request.Request(
        f"{SPAWNDROID_API}{path}",
        headers={
            "Authorization": f"Bearer {api_key}",
            "Accept": "application/json"
        },
        method="GET"
    )

    try:
        with urllib.request.urlopen(request, timeout=30) as response:
            return json.loads(response.read().decode("utf-8"))

    except urllib.error.HTTPError as error:
        detail = error.read().decode("utf-8", errors="replace")
        raise HTTPException(
            status_code=error.code,
            detail=detail
        )

    except Exception as error:
        raise HTTPException(
            status_code=502,
            detail=str(error)
        )


@app.get("/")
def home():
    return {
        "app": "VynPhone Cloud Engine",
        "status": "online"
    }


@app.get("/health")
def health():
    return {"status": "healthy"}


@app.get("/v1/spawndroid/apps")
def list_spawndroid_apps():
    return spawndroid_request("/apps")


@app.post("/v1/cloudphones/{phone_id}/start")
def start_phone(phone_id: str):
    return {
        "phone_id": phone_id,
        "status": "queued",
        "message": "Cloud phone start request received"
    }


@app.post("/v1/cloudphones/{phone_id}/stop")
def stop_phone(phone_id: str):
    return {
        "phone_id": phone_id,
        "status": "stopped"
    }
