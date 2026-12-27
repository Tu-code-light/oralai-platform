"""Benchmark Top-5 retrieval latency for OralAI RAG (W2-M3-01).

Supports two modes:
- ``--live``: connects to real PostgreSQL (pgvector) + Ollama (bge-m3) via ``.env``.
- ``--mock``: runs an offline in-memory cosine similarity simulation over 1024-dim
  vectors to verify percentile reporting and SLA calculations without live services.

Usage:
    python ai-core/scripts/bench_retrieval.py --mock --queries 30
    python ai-core/scripts/bench_retrieval.py --live --queries 30 --top-k 5
"""

from __future__ import annotations

import argparse
import math
import random
import statistics
import sys
import time
from pathlib import Path

AI_CORE_DIR = Path(__file__).resolve().parents[1]
if str(AI_CORE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_CORE_DIR))

from ai_core.rag.pipeline import (  # noqa: E402
    EMBEDDING_DIM,
    _connect_postgres,
    _get_database_url,
    retrieve_context,
)

SAMPLE_QUERIES = [
    "Boundary Value Analysis",
    "Equivalence Partitioning",
    "Decision Table Testing",
    "State Transition Testing",
    "Use Case Testing",
    "Exploratory Testing",
    "Error Guessing",
    "Checklist-Based Testing",
    "Regression Testing",
    "Confirmation Testing",
    "Component Testing",
    "Integration Testing",
    "System Testing",
    "Acceptance Testing",
    "Alpha Testing",
    "Beta Testing",
    "Test Plan",
    "Test Case",
    "Test Charter",
    "Test Suite",
    "Traceability Matrix",
    "Test Summary Report",
    "Stub",
    "Driver",
    "Defect Triage",
    "Root Cause Analysis",
    "Entry Criteria",
    "Exit Criteria",
    "Statement Coverage",
    "Branch Coverage",
]

SLA_MS = 300.0


def percentile(values: list[float], pct: float) -> float:
    """Compute linear-interpolated percentile for a non-empty list."""
    ordered = sorted(values)
    if len(ordered) == 1:
        return ordered[0]
    rank = (len(ordered) - 1) * (pct / 100.0)
    low = math.floor(rank)
    high = math.ceil(rank)
    if low == high:
        return ordered[low]
    weight = rank - low
    return ordered[low] * (1 - weight) + ordered[high] * weight


def run_mock_benchmark(num_queries: int, top_k: int) -> list[float]:
    rng = random.Random(42)
    corpus = [[rng.uniform(-1.0, 1.0) for _ in range(EMBEDDING_DIM)] for _ in range(50)]
    latencies: list[float] = []

    for i in range(num_queries):
        _ = SAMPLE_QUERIES[i % len(SAMPLE_QUERIES)]
        q = [rng.uniform(-1.0, 1.0) for _ in range(EMBEDDING_DIM)]
        start = time.perf_counter()
        q_norm = math.sqrt(sum(x * x for x in q))
        scores = []
        for doc in corpus:
            dot = sum(a * b for a, b in zip(q, doc))
            d_norm = math.sqrt(sum(x * x for x in doc))
            scores.append(dot / (q_norm * d_norm))
        scores.sort(reverse=True)
        _ = scores[:top_k]
        latencies.append((time.perf_counter() - start) * 1000.0)

    return latencies


def run_live_benchmark(num_queries: int, top_k: int) -> list[float]:
    latencies: list[float] = []
    conn = _connect_postgres(_get_database_url())
    try:
        # Warm-up query (first call loads model/index pages).
        _ = retrieve_context(SAMPLE_QUERIES[0], top_k=top_k, conn=conn)
        for i in range(num_queries):
            query = SAMPLE_QUERIES[i % len(SAMPLE_QUERIES)]
            res = retrieve_context(query, top_k=top_k, conn=conn)
            latencies.append(res["elapsed_ms"])
    finally:
        conn.close()
    return latencies


def print_report(mode: str, latencies: list[float], top_k: int) -> None:
    avg_ms = statistics.mean(latencies)
    min_ms = min(latencies)
    max_ms = max(latencies)
    p95_ms = percentile(latencies, 95.0)
    passed = sum(1 for x in latencies if x <= SLA_MS)

    print(f"=== OralAI Retrieval Benchmark ({mode.upper()}) ===")
    print(f"Queries     : {len(latencies)} (top_k={top_k})")
    print(f"Min latency : {min_ms:.2f} ms")
    print(f"Avg latency : {avg_ms:.2f} ms")
    print(f"P95 latency : {p95_ms:.2f} ms")
    print(f"Max latency : {max_ms:.2f} ms")
    print(f"SLA <= {SLA_MS:.0f}ms: {passed}/{len(latencies)} ({passed / len(latencies) * 100:.1f}%)")


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Benchmark Top-5 pgvector retrieval latency.")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--live", action="store_true", help="Chay voi PostgreSQL + Ollama that.")
    group.add_argument("--mock", action="store_true", help="Chay mo phong offline (khong can DB/Ollama).")
    parser.add_argument("--queries", type=int, default=30, help="So luong truy van benchmark (20-50).")
    parser.add_argument("--top-k", type=int, default=5, help="So ket qua Top-K (mac dinh: 5).")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    if args.queries <= 0:
        print("ERROR: --queries phai > 0", file=sys.stderr)
        return 1

    if args.mock:
        latencies = run_mock_benchmark(args.queries, args.top_k)
        print_report("mock", latencies, args.top_k)
        return 0

    try:
        latencies = run_live_benchmark(args.queries, args.top_k)
    except Exception as exc:  # noqa: BLE001
        print(f"ERROR live benchmark: {exc}", file=sys.stderr)
        return 1

    print_report("live", latencies, args.top_k)
    return 0


if __name__ == "__main__":
    sys.exit(main())
