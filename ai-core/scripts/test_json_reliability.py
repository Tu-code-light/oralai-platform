"""Reliability benchmark for Qwen JSON validation, retry, and fallback (W2-M3-03).

Tests 18 Vietnamese + English code-switched samples (easy, polysemous, and
noisy/out-of-domain terms) and reports:
- First-try valid JSON rate (%)
- Valid after retry rate (%)
- Fallback / needs_manual_review rate (%)
- Average classification latency (ms/case, target <= 1500 ms)

Usage:
    python ai-core/scripts/test_json_reliability.py --mock
    python ai-core/scripts/test_json_reliability.py --live
"""

from __future__ import annotations

import argparse
import json
import statistics
import sys
import time
from pathlib import Path
from typing import Any
from unittest.mock import patch

AI_CORE_DIR = Path(__file__).resolve().parents[1]
if str(AI_CORE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_CORE_DIR))

from ai_core.rag import pipeline  # noqa: E402

SLA_CLASSIFY_MS = 1500.0

# 18 curated test cases: easy, polysemous, and noisy/non-testing terms.
TEST_CASES: list[dict[str, str]] = [
    # Easy (10)
    {"kind": "easy", "term": "Boundary Value Analysis", "context": "Khi test tuoi tu 18 den 60 em dung boundary value analysis."},
    {"kind": "easy", "term": "Equivalence Partitioning", "context": "Nhom chia input thanh cac lop tuong duong bang equivalence partitioning."},
    {"kind": "easy", "term": "Decision Table", "context": "Em dung decision table de bao phu to hop dieu kien."},
    {"kind": "easy", "term": "regression test", "context": "Sau khi fix bug, team chay regression test toan bo chuc nang cu."},
    {"kind": "easy", "term": "integration test", "context": "Chung em viet integration test kiem tra API giua cac service."},
    {"kind": "easy", "term": "test plan", "context": "Truong nhom da cap nhat test plan cho sprint nay."},
    {"kind": "easy", "term": "test case", "context": "Moi yeu cau co it nhat 3 test case."},
    {"kind": "easy", "term": "defect", "context": "QA log mot defect muc do high tren Jira."},
    {"kind": "easy", "term": "root cause", "context": "Sau hop triage, team tim ra root cause cua loi."},
    {"kind": "easy", "term": "branch coverage", "context": "He thong dat 85% branch coverage tren module thanh toan."},
    # Polysemous (4)
    {"kind": "polysemous", "term": "stub", "context": "Do service bank chua xong nen em tao stub tra ve response gia."},
    {"kind": "polysemous", "term": "smoke", "context": "Sau deploy staging, QA chay nhanh bo smoke de check build."},
    {"kind": "polysemous", "term": "driver", "context": "Trong bottom-up integration, em viet driver goi module con."},
    {"kind": "polysemous", "term": "oracle", "context": "De biet ket qua mong doi, em tham chieu test oracle tu tai lieu nghiep vu."},
    # Noisy / non-testing (4)
    {"kind": "noisy", "term": "ca phe sua da", "context": "Sang nay em uong mot ly ca phe sua da truoc khi code."},
    {"kind": "noisy", "term": "hoa don tien dien", "context": "Thang nay nha em dong hoa don tien dien cao hon."},
    {"kind": "noisy", "term": "xe may", "context": "Em di xe may den truong de thuyet trinh."},
    {"kind": "noisy", "term": "bong da", "context": "Toi qua em xem tran bong da ngoai hang Anh."},
]


def _make_mock_responses(case: dict[str, str], index: int) -> list[dict[str, Any]]:
    """Simulate realistic LLM outputs across easy, retryable, and fallback cases."""
    term = case["term"]
    if case["kind"] == "noisy":
        # Low confidence triggers fallback / needs_manual_review.
        return [
            {
                "response": json.dumps(
                    {
                        "TERM": term,
                        "CANONICAL_FORM": term,
                        "CATEGORY": "Quality Types/Metrics",
                        "REASONING": "Not clearly related to ISTQB terminology.",
                        "CONFIDENCE": 0.35,
                    }
                )
            }
        ]
    if index == 2:
        # Invalid JSON on first try, valid after 1 retry.
        return [
            {"response": "{broken json"},
            {
                "response": json.dumps(
                    {
                        "TERM": term,
                        "CANONICAL_FORM": "Decision Table Testing",
                        "CATEGORY": "Testing Techniques",
                        "REASONING": "Matches black-box decision table testing.",
                        "CONFIDENCE": 0.91,
                    }
                )
            },
        ]
    if index == 7:
        # Missing keys on both attempts -> safe fallback.
        return [
            {"response": json.dumps({"TERM": term})},
            {"response": json.dumps({"TERM": term})},
        ]
    return [
        {
            "response": json.dumps(
                {
                    "TERM": term,
                    "CANONICAL_FORM": term.title(),
                    "CATEGORY": "Testing Techniques",
                    "REASONING": "Grounded in retrieved ISTQB glossary context.",
                    "CONFIDENCE": 0.90,
                }
            )
        }
    ]


def run_suite(mock: bool) -> list[dict[str, Any]]:
    results: list[dict[str, Any]] = []
    for idx, case in enumerate(TEST_CASES):
        if mock:
            responses = _make_mock_responses(case, idx)
            call_state = {"i": 0}

            def fake_generate(*_args: Any, **_kwargs: Any) -> tuple[dict[str, Any], str]:
                pos = min(call_state["i"], len(responses) - 1)
                call_state["i"] += 1
                time.sleep(0.002)
                return responses[pos], "json_schema"

            def fake_retrieve(*_args: Any, **_kwargs: Any) -> dict[str, Any]:
                return {
                    "query": case["term"],
                    "top_k": 5,
                    "matches": [],
                    "embed_ms": 1.0,
                    "db_ms": 1.0,
                    "elapsed_ms": 2.0,
                    "meets_sla_300ms": True,
                }

            with patch.object(pipeline, "retrieve_context", side_effect=fake_retrieve), patch.object(
                pipeline, "_generate_with_structured_output", side_effect=fake_generate
            ):
                results.append(pipeline.classify_term(case["term"], sentence_context=case["context"]))
        else:
            results.append(pipeline.classify_term(case["term"], sentence_context=case["context"]))
    return results


def print_summary(mode: str, results: list[dict[str, Any]]) -> None:
    total = len(results)
    first_try_valid = sum(1 for r in results if r.get("valid_on_first_try"))
    valid_after_retry = sum(
        1 for r in results if r.get("retry_count", 0) > 0 and not str(r.get("fallback_reason") or "").startswith(("invalid_json:", "missing_keys:"))
    )
    fallbacks = sum(1 for r in results if r.get("needs_manual_review"))
    avg_ms = statistics.mean(float(r.get("total_ms", 0.0)) for r in results)

    print(f"=== OralAI JSON Reliability Report ({mode.upper()}) ===")
    print(f"Total test cases             : {total}")
    print(f"Valid JSON on 1st try        : {first_try_valid}/{total} ({first_try_valid / total * 100:.1f}%)")
    print(f"Valid JSON after 1 retry     : {valid_after_retry}/{total} ({valid_after_retry / total * 100:.1f}%)")
    print(f"Fallback / Manual Review     : {fallbacks}/{total} ({fallbacks / total * 100:.1f}%)")
    print(f"Avg classification latency   : {avg_ms:.2f} ms/case (target <= {SLA_CLASSIFY_MS:.0f} ms)")


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description="Test Qwen JSON reliability & fallback rates.")
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--mock", action="store_true", help="Chay mo phong offline.")
    group.add_argument("--live", action="store_true", help="Chay live voi Ollama + pgvector.")
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    try:
        results = run_suite(mock=args.mock)
    except Exception as exc:  # noqa: BLE001
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    print_summary("mock" if args.mock else "live", results)
    return 0


if __name__ == "__main__":
    sys.exit(main())
