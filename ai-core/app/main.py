from fastapi import FastAPI

app = FastAPI(title="ORALAI AI Core")


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok"}
