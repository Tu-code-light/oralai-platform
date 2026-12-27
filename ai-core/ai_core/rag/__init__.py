"""Public interface for OralAI RAG classification module (W1-M3-04)."""

from .pipeline import (
    CATEGORIES,
    CLASSIFICATION_JSON_SCHEMA,
    CONFIDENCE_THRESHOLD,
    EMBEDDING_DIM,
    PROMPT_VERSION,
    classify_term,
    retrieve_context,
)

__all__ = [
    "CATEGORIES",
    "CLASSIFICATION_JSON_SCHEMA",
    "CONFIDENCE_THRESHOLD",
    "EMBEDDING_DIM",
    "PROMPT_VERSION",
    "retrieve_context",
    "classify_term",
]
