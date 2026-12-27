"""Quick verification script for local Ollama API, LLM generation, and embeddings.

Uses only the Python standard library so no extra dependencies are added to
ai-core/requirements.txt.

Usage:
    python ai-core/check_ollama.py
"""

from __future__ import annotations

import json
import os
import sys
import time
import urllib.error
import urllib.request

DEFAULT_OLLAMA_URL = "http://localhost:11434"
LLM_MODEL = os.getenv("OLLAMA_LLM_MODEL", "qwen2.5:3b")
EMBED_MODEL = os.getenv("OLLAMA_EMBED_MODEL", "bge-m3")
TIMEOUT_SECONDS = int(os.getenv("OLLAMA_TIMEOUT", "120"))


def _request_json(
    base_url: str,
    path: str,
    payload: dict | None = None,
    timeout: int = TIMEOUT_SECONDS,
) -> dict:
    url = f"{base_url.rstrip('/')}{path}"
    data = None
    headers = {"Accept": "application/json"}
    if payload is not None:
        data = json.dumps(payload).encode("utf-8")
        headers["Content-Type"] = "application/json"

    req = urllib.request.Request(url, data=data, headers=headers)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def check_ping(base_url: str) -> list[str]:
    print(f"[1/3] Ping Ollama API: {base_url}")
    version_info = _request_json(base_url, "/api/version", timeout=10)
    print(f"      OK - Ollama version: {version_info.get('version', 'unknown')}")

    tags_info = _request_json(base_url, "/api/tags", timeout=10)
    models = [m.get("name", "") for m in tags_info.get("models", [])]
    print(f"      Installed models ({len(models)}): {', '.join(models) if models else '(none)'}")
    return models


def check_generate(base_url: str, model: str) -> None:
    print(f"\n[2/3] Test sinh text ngan voi model: {model}")
    start = time.perf_counter()
    res = _request_json(
        base_url,
        "/api/generate",
        payload={
            "model": model,
            "prompt": "Tra loi trong 1 cau ngan: OralAI la gi?",
            "stream": False,
        },
    )
    elapsed = time.perf_counter() - start
    text = (res.get("response") or "").strip()
    print(f"      OK ({elapsed:.2f}s) - Response: {text}")


def check_embed(base_url: str, model: str) -> None:
    print(f"\n[3/3] Test tao vector embedding voi model: {model}")
    start = time.perf_counter()
    res = _request_json(
        base_url,
        "/api/embed",
        payload={
            "model": model,
            "input": "OralAI local RAG setup verification",
        },
    )
    elapsed = time.perf_counter() - start
    embeddings = res.get("embeddings") or []
    if not embeddings or not isinstance(embeddings[0], list):
        raise RuntimeError(f"Phan hoi embedding khong hop le: {res}")

    dim = len(embeddings[0])
    print(f"      OK ({elapsed:.2f}s) - Vector dimension: {dim}")


def main() -> int:
    base_url = os.getenv("OLLAMA_BASE_URL", DEFAULT_OLLAMA_URL)
    print("=== OralAI Ollama Local Check (W1-M3-01) ===")

    try:
        check_ping(base_url)
    except (urllib.error.URLError, TimeoutError, OSError) as exc:
        print(f"      FAIL - Khong ket noi duoc Ollama tai {base_url}: {exc}")
        print("      Goi y: Cai dat Ollama va chay 'ollama serve' truoc khi kiem tra.")
        return 1

    try:
        check_generate(base_url, LLM_MODEL)
    except (urllib.error.HTTPError, urllib.error.URLError, TimeoutError, OSError) as exc:
        print(f"      FAIL - Loi khi goi model '{LLM_MODEL}': {exc}")
        print(f"      Goi y: Kiem tra da pull model chua: ollama pull {LLM_MODEL}")
        return 1

    try:
        check_embed(base_url, EMBED_MODEL)
    except (urllib.error.HTTPError, urllib.error.URLError, TimeoutError, OSError, RuntimeError) as exc:
        print(f"      FAIL - Loi khi tao embedding voi '{EMBED_MODEL}': {exc}")
        print(f"      Goi y: Kiem tra da pull model chua: ollama pull {EMBED_MODEL}")
        return 1

    print("\nHoan tat kiem tra Ollama thanh cong.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
