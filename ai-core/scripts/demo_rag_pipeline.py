"""End-to-end demo script for the OralAI RAG pipeline (W1-M3-04).

Runs retrieve_context() and classify_term() on sample software testing terms,
printing Top-5 pgvector matches, Qwen JSON classification, and timings.

Usage:
    python ai-core/scripts/demo_rag_pipeline.py
    python ai-core/scripts/demo_rag_pipeline.py --terms "Boundary Value Analysis" "regression test" "stub"
"""

from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

# Allow running directly from repo root without installing as a package.
AI_CORE_DIR = Path(__file__).resolve().parents[1]
if str(AI_CORE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_CORE_DIR))

from ai_core.rag import classify_term, retrieve_context  # noqa: E402

DEFAULT_TERMS = [
    "Boundary Value Analysis",
    "regression test",
    "stub",
]


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Demo OralAI RAG pipeline end-to-end.")
    parser.add_argument(
        "--terms",
        nargs="+",
        default=DEFAULT_TERMS,
        help="Danh sach thuat ngu Kiem thu phan mem de test.",
    )
    parser.add_argument(
        "--top-k",
        type=int,
        default=5,
        help="So luong ngu canh lay tu pgvector (mac dinh: 5).",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    print("=== OralAI RAG Pipeline Demo (W1-M3-04) ===")

    for term in args.terms:
        print(f"\n--- Term: {term} ---")
        try:
            retrieval = retrieve_context(term, top_k=args.top_k)
        except Exception as exc:  # noqa: BLE001
            print(f"ERROR retrieve_context: {exc}", file=sys.stderr)
            return 1

        print(
            f"[Retrieval] {retrieval['elapsed_ms']:.2f} ms "
            f"(SLA <= 300ms: {retrieval['meets_sla_300ms']})"
        )
        for idx, match in enumerate(retrieval["matches"], start=1):
            print(
                f"  {idx}. [{match['similarity']:.4f}] {match['term']} "
                f"({match['category']}) - {match['definition'][:100]}"
            )

        classification = classify_term(term, top_k=args.top_k)
        output_json = {
            k: classification[k]
            for k in (
                "TERM",
                "CANONICAL_FORM",
                "CATEGORY",
                "REASONING",
                "CONFIDENCE",
                "fallback",
                "fallback_reason",
            )
        }
        print(
            f"[Classification] LLM: {classification['llm_ms']:.2f} ms | "
            f"Total: {classification['total_ms']:.2f} ms"
        )
        print(json.dumps(output_json, ensure_ascii=False, indent=2))

    return 0


if __name__ == "__main__":
    sys.exit(main())
