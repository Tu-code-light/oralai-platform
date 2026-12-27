"""Unit tests for ai_core.rag JSON validation and confidence gating (W1-M3-04)."""

from __future__ import annotations

import json
import sys
from pathlib import Path

AI_CORE_DIR = Path(__file__).resolve().parents[1]
if str(AI_CORE_DIR) not in sys.path:
    sys.path.insert(0, str(AI_CORE_DIR))

from ai_core.rag.pipeline import (  # noqa: E402
    CATEGORIES,
    CLASSIFICATION_JSON_SCHEMA,
    CONFIDENCE_THRESHOLD,
    PROMPT_VERSION,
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


def test_json_schema_and_prompt_version() -> None:
    assert PROMPT_VERSION == "v2.0"
    required = CLASSIFICATION_JSON_SCHEMA["required"]
    assert required == ["TERM", "CANONICAL_FORM", "CATEGORY", "REASONING", "CONFIDENCE"]
    assert CLASSIFICATION_JSON_SCHEMA["properties"]["CATEGORY"]["enum"] == list(CATEGORIES)
    assert CLASSIFICATION_JSON_SCHEMA["additionalProperties"] is False


def test_retry_recovers_from_invalid_json() -> None:
    from unittest.mock import patch
    from ai_core.rag import pipeline

    calls = {"count": 0}

    def fake_retrieve(*_args, **_kwargs):
        return {"query": "stub", "top_k": 5, "matches": [], "elapsed_ms": 1.0}

    def fake_generate(*_args, **_kwargs):
        calls["count"] += 1
        if calls["count"] == 1:
            return {"response": "not json"}, "json_schema"
        return {
            "response": json.dumps(
                {
                    "TERM": "stub",
                    "CANONICAL_FORM": "Stub",
                    "CATEGORY": "Test Artifacts/Work Products",
                    "REASONING": "Recovered after format reminder.",
                    "CONFIDENCE": 0.9,
                }
            )
        }, "json_schema"

    with patch.object(pipeline, "retrieve_context", side_effect=fake_retrieve), patch.object(
        pipeline, "_generate_with_structured_output", side_effect=fake_generate
    ):
        result = pipeline.classify_term("stub", sentence_context="dummy stub")

    assert calls["count"] == 2
    assert result["retry_count"] == 1
    assert result["valid_on_first_try"] is False
    assert result["needs_manual_review"] is False
    assert result["CATEGORY"] == "Test Artifacts/Work Products"


def test_needs_manual_review_set_on_fallback() -> None:
    raw = json.dumps(
        {
            "TERM": "stub",
            "CANONICAL_FORM": "Stub",
            "CATEGORY": "Test Artifacts/Work Products",
            "REASONING": "Low certainty.",
            "CONFIDENCE": 0.5,
        }
    )
    result = _validate_classification_payload("stub", raw)
    assert result["fallback"] is True
    assert result["needs_manual_review"] is True
