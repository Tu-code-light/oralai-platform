"""Clean RAG retrieval & ISTQB term classification module for M1 Redis Worker.

Exposes two primary functions:
- ``retrieve_context(term_or_query: str, top_k: int = 5) -> dict``
- ``classify_term(term: str, sentence_context: str = "") -> dict``

Uses Python standard library for ``.env`` loading and Ollama HTTP calls, and
lazy-imports ``psycopg`` (v3) or ``psycopg2`` for pgvector queries so no extra
dependencies are added to ``ai-core/requirements.txt``.
"""

from __future__ import annotations

import json
import os
import re
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

DEFAULT_OLLAMA_URL = "http://localhost:11434"
DEFAULT_LLM_MODEL = "qwen2.5:3b"
DEFAULT_EMBED_MODEL = "bge-m3"
DEFAULT_TIMEOUT_SECONDS = 120
EMBEDDING_DIM = 1024
CONFIDENCE_THRESHOLD = 0.75

CATEGORIES: tuple[str, ...] = (
    "Testing Techniques",
    "Test Levels/Phases",
    "Test Artifacts/Work Products",
    "Defect & Execution Management",
    "Quality Types/Metrics",
)

SYSTEM_PROMPT = f"""You are an ISTQB CTFL v4.0.1 terminology classification engine for OralAI.
Your job is to classify a software testing term into EXACTLY ONE of these 5 categories:
- {CATEGORIES[0]}
- {CATEGORIES[1]}
- {CATEGORIES[2]}
- {CATEGORIES[3]}
- {CATEGORIES[4]}

Rules:
1. Respond with a SINGLE valid JSON object only. Do NOT include markdown fences or extra text.
2. Use the provided ISTQB Glossary context to ground your classification.
3. The JSON object MUST contain EXACTLY these 5 keys:
   - "TERM": original input term (string)
   - "CANONICAL_FORM": standardized ISTQB English term (string)
   - "CATEGORY": one of the 5 exact category names listed above (string)
   - "REASONING": concise explanation referencing the retrieved context (string)
   - "CONFIDENCE": float between 0.0 and 1.0 reflecting classification certainty (number)
"""

COSINE_QUERY_SQL = """
SELECT
    id,
    term,
    definition,
    category,
    1 - (embedding <=> %s::vector) AS similarity
FROM istqb_ontology
ORDER BY embedding <=> %s::vector ASC
LIMIT %s;
"""

_JSON_OBJECT_RE = re.compile(r"\{.*\}", re.DOTALL)


def _load_env_file(env_path: Path = Path(".env")) -> None:
    if not env_path.is_file():
        return
    for raw_line in env_path.read_text(encoding="utf-8", errors="replace").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        key = key.strip()
        value = value.strip().strip('"').strip("'")
        if key and key not in os.environ:
            os.environ[key] = value


def _get_database_url() -> str:
    _load_env_file()
    url = os.getenv("DATABASE_URL") or os.getenv("AI_CORE_DATABASE_URL")
    if url:
        return url

    host = os.getenv("POSTGRES_HOST") or os.getenv("PGHOST")
    port = os.getenv("POSTGRES_PORT") or os.getenv("PGPORT") or "5432"
    db = os.getenv("POSTGRES_DB") or os.getenv("PGDATABASE")
    user = os.getenv("POSTGRES_USER") or os.getenv("PGUSER")
    password = os.getenv("POSTGRES_PASSWORD") or os.getenv("PGPASSWORD")
    if host and db and user and password is not None:
        return f"postgresql://{user}:{password}@{host}:{port}/{db}"

    raise RuntimeError(
        "Missing PostgreSQL connection configuration. Set DATABASE_URL "
        "(or AI_CORE_DATABASE_URL) in environment or .env."
    )


def _connect_postgres(database_url: str) -> Any:
    try:
        import psycopg  # type: ignore[import-not-found]

        return psycopg.connect(database_url)
    except ImportError:
        pass

    try:
        import psycopg2  # type: ignore[import-not-found]

        return psycopg2.connect(database_url)
    except ImportError as exc:
        raise RuntimeError(
            "No PostgreSQL driver installed. Install 'psycopg[binary]' or 'psycopg2-binary'."
        ) from exc


def _post_json(base_url: str, path: str, payload: dict[str, Any], timeout: int) -> dict[str, Any]:
    url = f"{base_url.rstrip('/')}{path}"
    data = json.dumps(payload).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=data,
        headers={"Content-Type": "application/json", "Accept": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return json.loads(resp.read().decode("utf-8"))


def _embed_text(text: str, base_url: str, model: str, timeout: int) -> list[float]:
    data = _post_json(base_url, "/api/embed", {"model": model, "input": text}, timeout)
    embeddings = data.get("embeddings") or []
    if not embeddings or not isinstance(embeddings[0], list):
        raise RuntimeError(f"Invalid embedding response from Ollama: {data}")
    vector = [float(x) for x in embeddings[0]]
    if len(vector) != EMBEDDING_DIM:
        raise RuntimeError(
            f"Unexpected embedding dimension {len(vector)}; expected {EMBEDDING_DIM}."
        )
    return vector


def _format_pgvector(vector: list[float]) -> str:
    return "[" + ",".join(f"{x:.8f}" for x in vector) + "]"


def _format_context_block(matches: list[dict[str, Any]]) -> str:
    if not matches:
        return "No matching ISTQB glossary entries were retrieved."
    lines = []
    for idx, item in enumerate(matches, start=1):
        lines.append(
            f"{idx}. Term: {item['term']} | Category: {item['category']} | "
            f"Similarity: {item['similarity']:.4f}\n"
            f"   Definition: {item['definition']}"
        )
    return "\n".join(lines)


def _extract_json_object(raw_text: str) -> dict[str, Any]:
    text = raw_text.strip()
    try:
        parsed = json.loads(text)
    except json.JSONDecodeError:
        match = _JSON_OBJECT_RE.search(text)
        if not match:
            raise ValueError("No JSON object found in model response.") from None
        parsed = json.loads(match.group(0))

    if not isinstance(parsed, dict):
        raise ValueError("Model response JSON must be an object.")
    return parsed


def _build_fallback_result(
    term: str,
    reason: str,
    raw_response: str | None = None,
    parsed_partial: dict[str, Any] | None = None,
    confidence: float = 0.0,
) -> dict[str, Any]:
    partial = parsed_partial or {}
    category = str(partial.get("CATEGORY", "")).strip()
    if category not in CATEGORIES:
        category = "UNKNOWN"

    return {
        "TERM": term,
        "CANONICAL_FORM": str(partial.get("CANONICAL_FORM") or term).strip(),
        "CATEGORY": category,
        "REASONING": str(partial.get("REASONING") or f"Fallback triggered: {reason}").strip(),
        "CONFIDENCE": round(confidence, 4),
        "fallback": True,
        "fallback_reason": reason,
        "threshold": CONFIDENCE_THRESHOLD,
        "raw_response": raw_response,
    }


def _validate_classification_payload(term: str, raw_text: str) -> dict[str, Any]:
    try:
        data = _extract_json_object(raw_text)
    except (json.JSONDecodeError, ValueError) as exc:
        return _build_fallback_result(term, f"invalid_json: {exc}", raw_response=raw_text)

    required_keys = ("TERM", "CANONICAL_FORM", "CATEGORY", "REASONING", "CONFIDENCE")
    missing = [key for key in required_keys if key not in data]
    if missing:
        return _build_fallback_result(
            term,
            f"missing_keys: {', '.join(missing)}",
            raw_response=raw_text,
            parsed_partial=data,
        )

    category = str(data["CATEGORY"]).strip()
    if category not in CATEGORIES:
        return _build_fallback_result(
            term,
            f"invalid_category: '{category}'",
            raw_response=raw_text,
            parsed_partial=data,
        )

    try:
        confidence = float(data["CONFIDENCE"])
    except (TypeError, ValueError):
        return _build_fallback_result(
            term,
            f"invalid_confidence: {data['CONFIDENCE']!r}",
            raw_response=raw_text,
            parsed_partial=data,
        )

    confidence = max(0.0, min(1.0, confidence))
    result: dict[str, Any] = {
        "TERM": str(data["TERM"]).strip() or term,
        "CANONICAL_FORM": str(data["CANONICAL_FORM"]).strip() or term,
        "CATEGORY": category,
        "REASONING": str(data["REASONING"]).strip(),
        "CONFIDENCE": round(confidence, 4),
        "fallback": False,
        "fallback_reason": None,
        "threshold": CONFIDENCE_THRESHOLD,
    }

    if confidence < CONFIDENCE_THRESHOLD:
        result["fallback"] = True
        result["fallback_reason"] = (
            f"low_confidence: {confidence:.4f} < {CONFIDENCE_THRESHOLD:.2f}"
        )

    return result


def retrieve_context(term_or_query: str, top_k: int = 5) -> dict[str, Any]:
    """Embed a query with bge-m3 and retrieve top-k ISTQB definitions via pgvector cosine similarity."""
    query = term_or_query.strip()
    if not query:
        raise ValueError("term_or_query must not be empty.")
    if top_k <= 0:
        raise ValueError("top_k must be a positive integer.")

    _load_env_file()
    ollama_url = os.getenv("OLLAMA_BASE_URL", DEFAULT_OLLAMA_URL)
    embed_model = os.getenv("OLLAMA_EMBED_MODEL", DEFAULT_EMBED_MODEL)
    timeout = int(os.getenv("OLLAMA_TIMEOUT", str(DEFAULT_TIMEOUT_SECONDS)))

    start = time.perf_counter()
    vector = _embed_text(query, ollama_url, embed_model, timeout)
    pg_vector = _format_pgvector(vector)

    conn = _connect_postgres(_get_database_url())
    try:
        with conn.cursor() as cur:
            cur.execute(COSINE_QUERY_SQL, (pg_vector, pg_vector, top_k))
            rows = cur.fetchall()
    finally:
        conn.close()

    elapsed_ms = (time.perf_counter() - start) * 1000.0
    matches = [
        {
            "id": row[0],
            "term": row[1],
            "definition": row[2],
            "category": row[3],
            "similarity": round(float(row[4]), 4),
        }
        for row in rows
    ]

    return {
        "query": query,
        "top_k": top_k,
        "matches": matches,
        "elapsed_ms": round(elapsed_ms, 2),
        "meets_sla_300ms": elapsed_ms <= 300.0,
    }


def classify_term(term: str, sentence_context: str = "", top_k: int = 5) -> dict[str, Any]:
    """Retrieve ISTQB context and classify a term via qwen2.5:3b with JSON validation & confidence gating."""
    clean_term = term.strip()
    if not clean_term:
        raise ValueError("term must not be empty.")

    _load_env_file()
    ollama_url = os.getenv("OLLAMA_BASE_URL", DEFAULT_OLLAMA_URL)
    llm_model = os.getenv("OLLAMA_LLM_MODEL", DEFAULT_LLM_MODEL)
    timeout = int(os.getenv("OLLAMA_TIMEOUT", str(DEFAULT_TIMEOUT_SECONDS)))

    total_start = time.perf_counter()
    query = f"{clean_term} {sentence_context}".strip() if sentence_context.strip() else clean_term
    retrieval = retrieve_context(query, top_k=top_k)

    user_prompt = (
        f"TERM: {clean_term}\n"
        f"SENTENCE_CONTEXT: {sentence_context.strip() or '(none)'}\n\n"
        f"RETRIEVED_ISTQB_CONTEXT:\n{_format_context_block(retrieval['matches'])}\n\n"
        "Return ONLY the required JSON object."
    )

    llm_start = time.perf_counter()
    try:
        response = _post_json(
            ollama_url,
            "/api/generate",
            {
                "model": llm_model,
                "system": SYSTEM_PROMPT,
                "prompt": user_prompt,
                "format": "json",
                "stream": False,
                "options": {"temperature": 0.0},
            },
            timeout=timeout,
        )
        raw_output = str(response.get("response") or "")
        result = _validate_classification_payload(clean_term, raw_output)
    except (urllib.error.URLError, TimeoutError, OSError, RuntimeError) as exc:
        result = _build_fallback_result(clean_term, f"ollama_error: {exc}")

    llm_elapsed_ms = (time.perf_counter() - llm_start) * 1000.0
    total_elapsed_ms = (time.perf_counter() - total_start) * 1000.0

    result["retrieval_ms"] = retrieval["elapsed_ms"]
    result["llm_ms"] = round(llm_elapsed_ms, 2)
    result["total_ms"] = round(total_elapsed_ms, 2)
    result["retrieved_matches"] = retrieval["matches"]
    return result
