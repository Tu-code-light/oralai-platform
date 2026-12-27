"""Unit tests for ai_core.rag JSON validation and confidence gating (W1-M3-04)."""

from __future__ import annotations

import json
import sys
from pathlib import Path

AI_CORE_DIR = Path(__file__).resolve().parents[1]
if str(AI_CORE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_CORE_DIR))

from ai_core.rag.pipeline import (  # noqa: E402
    CONFIDENCE_THRESHOLD,
    _validate_classification_payload,
)


def test_valid_high_confidence_payload() -> None:
    raw = json.dumps(
        {
            "TERM": "Boundary Value Analysis",
            "CANONICAL_FORM": "Boundary Value Analysis",
            "CATEGORY": "Testing Techniques",
            "REASONING": "Matches black-box test technique definition.",
            "CONFIDENCE": 0.92,
        }
    )
    result = _validate_classification_payload("Boundary Value Analysis", raw)
    assert result["fallback"] is False
    assert result["fallback_reason"] is None
    assert result["CATEGORY"] == "Testing Techniques"
    assert result["CONFIDENCE"] == 0.92


def test_low_confidence_triggers_fallback() -> None:
    raw = json.dumps(
        {
            "TERM": "stub",
            "CANONICAL_FORM": "Stub",
            "CATEGORY": "Test Artifacts/Work Products",
            "REASONING": "Weak match in retrieved context.",
            "CONFIDENCE": 0.60,
        }
    )
    result = _validate_classification_payload("stub", raw)
    assert result["fallback"] is True
    assert f"{CONFIDENCE_THRESHOLD:.2f}" in str(result["fallback_reason"])


def test_invalid_json_triggers_fallback() -> None:
    result = _validate_classification_payload("regression test", "not valid json {{{")
    assert result["fallback"] is True
    assert result["CATEGORY"] == "UNKNOWN"
    assert str(result["fallback_reason"]).startswith("invalid_json:")


def test_invalid_category_triggers_fallback() -> None:
    raw = json.dumps(
        {
            "TERM": "stub",
            "CANONICAL_FORM": "Stub",
            "CATEGORY": "Other Category",
            "REASONING": "Unknown group.",
            "CONFIDENCE": 0.95,
        }
    )
    result = _validate_classification_payload("stub", raw)
    assert result["fallback"] is True
    assert "invalid_category" in str(result["fallback_reason"])
