
from fastapi import FastAPI

app = FastAPI(title="VynPhone Cloud Engine")

@app.get("/")
def home():
    return {
        "app": "VynPhone Cloud Engine",
        "status": "online"
    }

@app.get("/health")
def health():
    return {"status": "healthy"}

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
  
