"""Embed ISTQB Glossary v4.0.1 entries with Ollama (bge-m3) and upsert into pgvector.

Reads database credentials and Ollama settings from environment variables or a
local ``.env`` file (never hardcodes passwords). Uses the Python standard library
for ``.env`` loading and Ollama HTTP calls, and supports ``psycopg`` (v3) or
``psycopg2`` for PostgreSQL connectivity without modifying
``ai-core/requirements.txt``.

Usage:
    python ai-core/scripts/embed_istqb_to_pgvector.py
    python ai-core/scripts/embed_istqb_to_pgvector.py --input ai-core/data/processed/istqb_glossary_v4_0_1.json
"""

from __future__ import annotations

import argparse
import json
import os
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path
from typing import Any

DEFAULT_INPUT = Path("ai-core/data/processed/istqb_glossary_v4_0_1.json")
DEFAULT_ENV_FILE = Path(".env")
DEFAULT_OLLAMA_URL = "http://localhost:11434"
DEFAULT_EMBED_MODEL = "bge-m3"
EMBEDDING_DIM = 1024

CREATE_EXTENSION_SQL = "CREATE EXTENSION IF NOT EXISTS vector;"
CREATE_TABLE_SQL = f"""
CREATE TABLE IF NOT EXISTS istqb_ontology (
    id BIGSERIAL PRIMARY KEY,
    term TEXT NOT NULL UNIQUE,
    definition TEXT NOT NULL,
    category TEXT NOT NULL,
    embedding vector({EMBEDDING_DIM}) NOT NULL
);
"""
CREATE_HNSW_INDEX_SQL = """
CREATE INDEX IF NOT EXISTS idx_istqb_ontology_embedding_hnsw
    ON istqb_ontology
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
"""
UPSERT_SQL = """
INSERT INTO istqb_ontology (term, definition, category, embedding)
VALUES (%s, %s, %s, %s::vector)
ON CONFLICT (term) DO UPDATE SET
    definition = EXCLUDED.definition,
    category = EXCLUDED.category,
    embedding = EXCLUDED.embedding;
"""


def load_env_file(env_path: Path) -> None:
    """Populate os.environ with KEY=VALUE pairs from a .env file if not already set."""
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


def get_database_url() -> str:
    """Read DATABASE_URL (or build from PG* env vars) without hardcoding secrets."""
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
        "Thieu cau hinh ket noi PostgreSQL. Hay dat DATABASE_URL (hoac AI_CORE_DATABASE_URL) "
        "trong file .env hoac bien moi truong."
    )


def connect_postgres(database_url: str) -> Any:
    """Open a PostgreSQL connection using psycopg (v3) or psycopg2."""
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
            "Chua cai driver PostgreSQL. Hay cai 'psycopg[binary]' hoac 'psycopg2-binary' "
            "trong moi truong chay script (khong can sua ai-core/requirements.txt)."
        ) from exc


def fetch_embedding(base_url: str, model: str, text: str, timeout: int) -> list[float]:
    """Call Ollama /api/embed and validate the returned vector dimension."""
    url = f"{base_url.rstrip('/')}/api/embed"
    payload = json.dumps({"model": model, "input": text}).encode("utf-8")
    req = urllib.request.Request(
        url,
        data=payload,
        headers={"Content-Type": "application/json", "Accept": "application/json"},
    )
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        data = json.loads(resp.read().decode("utf-8"))

    embeddings = data.get("embeddings") or []
    if not embeddings or not isinstance(embeddings[0], list):
        raise RuntimeError(f"Phan hoi embedding khong hop le tu Ollama: {data}")

    vector = [float(x) for x in embeddings[0]]
    if len(vector) != EMBEDDING_DIM:
        raise RuntimeError(
            f"Kich thuoc vector khong khop: nhan duoc {len(vector)}, "
            f"yeu cau {EMBEDDING_DIM} cho model '{model}'."
        )
    return vector


def format_pgvector(vector: list[float]) -> str:
    """Format a float list as a pgvector literal string: '[0.1,0.2,...]'."""
    return "[" + ",".join(f"{x:.8f}" for x in vector) + "]"


def build_embedding_text(record: dict[str, Any]) -> str:
    """Combine term and definition to provide richer embedding context."""
    term = str(record["term"]).strip()
    definition = str(record["definition"]).strip()
    return f"{term}: {definition}"


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Embed ISTQB Glossary v4.0.1 JSON using Ollama bge-m3 and upsert into pgvector."
    )
    parser.add_argument(
        "--input",
        type=Path,
        default=DEFAULT_INPUT,
        help=f"Duong dan file JSON ISTQB (mac dinh: {DEFAULT_INPUT}).",
    )
    parser.add_argument(
        "--env-file",
        type=Path,
        default=DEFAULT_ENV_FILE,
        help=f"Duong dan file .env (mac dinh: {DEFAULT_ENV_FILE}).",
    )
    parser.add_argument(
        "--limit",
        type=int,
        default=None,
        help="Gioi han so thuat ngu de test nhanh.",
    )
    parser.add_argument(
        "--timeout",
        type=int,
        default=120,
        help="Timeout (giay) cho moi lan goi Ollama API.",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    start_total = time.perf_counter()

    load_env_file(args.env_file)
    ollama_url = os.getenv("OLLAMA_BASE_URL", DEFAULT_OLLAMA_URL)
    embed_model = os.getenv("OLLAMA_EMBED_MODEL", DEFAULT_EMBED_MODEL)

    if not args.input.is_file():
        print(f"ERROR: Khong tim thay file JSON dau vao: {args.input}", file=sys.stderr)
        return 1

    try:
        records = json.loads(args.input.read_text(encoding="utf-8"))
        if not isinstance(records, list):
            raise ValueError("File JSON phai la mot mang cac object.")
    except (OSError, json.JSONDecodeError, ValueError) as exc:
        print(f"ERROR: Khong doc duoc file JSON: {exc}", file=sys.stderr)
        return 1

    if args.limit is not None:
        records = records[: args.limit]

    total = len(records)
    if total == 0:
        print("Khong co thuat ngu nao trong file JSON de xu ly.")
        return 0

    try:
        database_url = get_database_url()
        conn = connect_postgres(database_url)
    except Exception as exc:  # noqa: BLE001
        print(f"ERROR: Khong ket noi duoc PostgreSQL: {exc}", file=sys.stderr)
        return 1

    print(f"=== OralAI ISTQB -> pgvector (W1-M3-03) ===")
    print(f"Input  : {args.input} ({total} terms)")
    print(f"Ollama : {ollama_url} | Model: {embed_model}")

    try:
        with conn:
            with conn.cursor() as cur:
                cur.execute(CREATE_EXTENSION_SQL)
                cur.execute(CREATE_TABLE_SQL)
                cur.execute(CREATE_HNSW_INDEX_SQL)

                for idx, record in enumerate(records, start=1):
                    term = str(record["term"]).strip()
                    definition = str(record["definition"]).strip()
                    category = str(record["category"]).strip()
                    embed_text = build_embedding_text(record)

                    vector = fetch_embedding(ollama_url, embed_model, embed_text, args.timeout)
                    cur.execute(
                        UPSERT_SQL,
                        (term, definition, category, format_pgvector(vector)),
                    )

                    if idx == 1 or idx % 10 == 0 or idx == total:
                        elapsed = time.perf_counter() - start_total
                        print(f"[{idx}/{total}] Upserted '{term}' ({elapsed:.2f}s)")
    except (urllib.error.URLError, TimeoutError, RuntimeError, KeyError, OSError) as exc:
        print(f"ERROR: Loi trong qua trinh nhung/upsert: {exc}", file=sys.stderr)
        return 1
    finally:
        conn.close()

    total_elapsed = time.perf_counter() - start_total
    print(f"Hoan tat! Da upsert {total} thuat ngu trong {total_elapsed:.2f}s.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
