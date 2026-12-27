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

PROMPT_VERSION = "v2.0"

CLASSIFICATION_JSON_SCHEMA: dict[str, Any] = {
    "type": "object",
    "properties": {
        "TERM": {"type": "string"},
        "CANONICAL_FORM": {"type": "string"},
        "CATEGORY": {"type": "string", "enum": list(CATEGORIES)},
        "REASONING": {"type": "string"},
        "CONFIDENCE": {"type": "number", "minimum": 0.0, "maximum": 1.0},
    },
    "required": ["TERM", "CANONICAL_FORM", "CATEGORY", "REASONING", "CONFIDENCE"],
    "additionalProperties": False,
}

SYSTEM_PROMPT = f"""You are an ISTQB CTFL v4.0.1 terminology classification engine for OralAI.
Prompt Version: {PROMPT_VERSION}

Your job is to classify a software testing term (possibly from Vietnamese sentences with English testing terms) into EXACTLY ONE of these 5 categories:
- {CATEGORIES[0]}
- {CATEGORIES[1]}
- {CATEGORIES[2]}
- {CATEGORIES[3]}
- {CATEGORIES[4]}

Rules:
1. Respond with a SINGLE valid JSON object only. Do NOT include markdown fences or extra text.
2. Ground your classification in the provided ISTQB Glossary context and the sentence context.
3. The JSON object MUST contain EXACTLY these 5 keys:
   - "TERM": original input term (string)
   - "CANONICAL_FORM": standardized ISTQB English term (string)
   - "CATEGORY": one of the 5 exact category names listed above (string)
   - "REASONING": concise explanation referencing the retrieved context (string)
   - "CONFIDENCE": float between 0.0 and 1.0 reflecting classification certainty (number)
4. Disambiguate polysemous terms using SENTENCE_CONTEXT (e.g., "stub" as a test double vs. payment stub; "smoke" as smoke testing vs. fire smoke).

Few-shot examples:

Example 1 (Vietnamese + English technique term):
TERM: "boundary value"
SENTENCE_CONTEXT: "Khi test form nhập tuổi từ 18 đến 60, nhóm em áp dụng kỹ thuật boundary value để chọn các giá trị 17, 18, 60, 61."
Output:
{{"TERM": "boundary value", "CANONICAL_FORM": "Boundary Value Analysis", "CATEGORY": "Testing Techniques", "REASONING": "Context describes selecting edge values (17, 18, 60, 61) for an input range, which is Boundary Value Analysis, a black-box testing technique.", "CONFIDENCE": 0.96}}

Example 2 (Polysemous term "stub" in software testing context):
TERM: "stub"
SENTENCE_CONTEXT: "Trong integration test, do payment gateway chưa hoàn thiện nên em viết một stub trả về mã thành công giả lập."
Output:
{{"TERM": "stub", "CANONICAL_FORM": "Stub", "CATEGORY": "Test Artifacts/Work Products", "REASONING": "In the sentence, 'stub' refers to a skeletal/dummy software component used as a test double during integration testing, which is a test artifact/work product.", "CONFIDENCE": 0.91}}

Example 3 (Polysemous term "smoke" in build verification context):
TERM: "smoke"
SENTENCE_CONTEXT: "Sau khi deploy bản build mới lên staging, QA chạy nhanh bộ smoke để đảm bảo các luồng chính không bị crash."
Output:
{{"TERM": "smoke", "CANONICAL_FORM": "Smoke Test", "CATEGORY": "Test Levels/Phases", "REASONING": "In this deployment context, 'smoke' refers to smoke testing — a quick sanity check phase on a new build before deeper testing.", "CONFIDENCE": 0.89}}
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
DEFAULT_HNSW_EF_SEARCH = 40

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
        "needs_manual_review": True,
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
        "needs_manual_review": False,
        "fallback_reason": None,
        "threshold": CONFIDENCE_THRESHOLD,
    }

    if confidence < CONFIDENCE_THRESHOLD:
        result["fallback"] = True
        result["needs_manual_review"] = True
        result["fallback_reason"] = (
            f"low_confidence: {confidence:.4f} < {CONFIDENCE_THRESHOLD:.2f}"
        )

    return result


def retrieve_context(
    term_or_query: str,
    top_k: int = 5,
    conn: Any | None = None,
) -> dict[str, Any]:
    """Embed a query with bge-m3 and retrieve top-k ISTQB definitions via HNSW cosine similarity.

    Uses the ``<=>`` cosine distance operator so PostgreSQL leverages the HNSW
    ``vector_cosine_ops`` index (``idx_istqb_ontology_embedding_hnsw``).
    Pass an existing DB connection via ``conn`` when calling repeatedly (e.g., in
    a worker loop or benchmark) to avoid per-call connection setup overhead.
    """
    query = term_or_query.strip()
    if not query:
        raise ValueError("term_or_query must not be empty.")
    if top_k <= 0:
        raise ValueError("top_k must be a positive integer.")

    _load_env_file()
    ollama_url = os.getenv("OLLAMA_BASE_URL", DEFAULT_OLLAMA_URL)
    embed_model = os.getenv("OLLAMA_EMBED_MODEL", DEFAULT_EMBED_MODEL)
    timeout = int(os.getenv("OLLAMA_TIMEOUT", str(DEFAULT_TIMEOUT_SECONDS)))
    ef_search = int(os.getenv("PGVECTOR_HNSW_EF_SEARCH", str(DEFAULT_HNSW_EF_SEARCH)))

    start_total = time.perf_counter()
    embed_start = time.perf_counter()
    vector = _embed_text(query, ollama_url, embed_model, timeout)
    embed_ms = (time.perf_counter() - embed_start) * 1000.0
    pg_vector = _format_pgvector(vector)

    owns_conn = conn is None
    db_conn = _connect_postgres(_get_database_url()) if owns_conn else conn
    db_start = time.perf_counter()
    try:
        with db_conn.cursor() as cur:
            # Tune HNSW recall/latency trade-off for this query session.
            cur.execute("SET LOCAL hnsw.ef_search = %s;", (ef_search,))
            cur.execute(COSINE_QUERY_SQL, (pg_vector, pg_vector, top_k))
            rows = cur.fetchall()
    finally:
        if owns_conn:
            db_conn.close()
    db_ms = (time.perf_counter() - db_start) * 1000.0
    elapsed_ms = (time.perf_counter() - start_total) * 1000.0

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
        "embed_ms": round(embed_ms, 2),
        "db_ms": round(db_ms, 2),
        "elapsed_ms": round(elapsed_ms, 2),
        "meets_sla_300ms": elapsed_ms <= 300.0,
    }


def _generate_with_structured_output(
    ollama_url: str,
    llm_model: str,
    user_prompt: str,
    timeout: int,
) -> tuple[dict[str, Any], str]:
    """Call Ollama /api/generate with JSON Schema structured output.

    Falls back to ``format: "json"`` if the local Ollama version rejects a
    schema object with HTTP 400.
    """
    base_payload: dict[str, Any] = {
        "model": llm_model,
        "system": SYSTEM_PROMPT,
        "prompt": user_prompt,
        "stream": False,
        "options": {"temperature": 0.0},
    }
    try:
        res = _post_json(
            ollama_url,
            "/api/generate",
            {**base_payload, "format": CLASSIFICATION_JSON_SCHEMA},
            timeout=timeout,
        )
        return res, "json_schema"
    except urllib.error.HTTPError as exc:
        if exc.code != 400:
            raise
        res = _post_json(
            ollama_url,
            "/api/generate",
            {**base_payload, "format": "json"},
            timeout=timeout,
        )
        return res, "json_fallback"


def _should_retry_format(result: dict[str, Any]) -> bool:
    reason = str(result.get("fallback_reason") or "")
    return reason.startswith("invalid_json:") or reason.startswith("missing_keys:")


def classify_term(term: str, sentence_context: str = "", top_k: int = 5) -> dict[str, Any]:
    """Retrieve ISTQB context and classify a term via qwen2.5:3b with JSON Schema, 1 retry & confidence gating."""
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
    output_mode = "error"
    retry_count = 0
    valid_on_first_try = False
    try:
        response, output_mode = _generate_with_structured_output(
            ollama_url,
            llm_model,
            user_prompt,
            timeout,
        )
        raw_output = str(response.get("response") or "")
        result = _validate_classification_payload(clean_term, raw_output)
        valid_on_first_try = not _should_retry_format(result) and not str(
            result.get("fallback_reason") or ""
        ).startswith(("invalid_category:", "invalid_confidence:"))

        if _should_retry_format(result):
            retry_count = 1
            retry_prompt = (
                f"{user_prompt}\n\n"
                f"IMPORTANT: Your previous output was invalid ({result['fallback_reason']}). "
                "Return ONLY one valid JSON object with EXACTLY these 5 keys: "
                "TERM, CANONICAL_FORM, CATEGORY, REASONING, CONFIDENCE."
            )
            response, output_mode = _generate_with_structured_output(
                ollama_url,
                llm_model,
                retry_prompt,
                timeout,
            )
            raw_output = str(response.get("response") or "")
            result = _validate_classification_payload(clean_term, raw_output)
    except (urllib.error.URLError, TimeoutError, OSError, RuntimeError) as exc:
        result = _build_fallback_result(clean_term, f"ollama_error: {exc}")

    llm_elapsed_ms = (time.perf_counter() - llm_start) * 1000.0
    total_elapsed_ms = (time.perf_counter() - total_start) * 1000.0

    result["prompt_version"] = PROMPT_VERSION
    result["format_mode"] = output_mode
    result["retry_count"] = retry_count
    result["valid_on_first_try"] = valid_on_first_try
    result["retrieval_ms"] = retrieval["elapsed_ms"]
    result["llm_ms"] = round(llm_elapsed_ms, 2)
    result["total_ms"] = round(total_elapsed_ms, 2)
    result["retrieved_matches"] = retrieval["matches"]
    return result
