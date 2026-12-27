"""Public interface for OralAI RAG classification module (W1-M3-04)."""

from .pipeline import (
    CATEGORIES,
    CONFIDENCE_THRESHOLD,
    EMBEDDING_DIM,
    classify_term,
    retrieve_context,
)

__all__ = [
    "CATEGORIES",
    "CONFIDENCE_THRESHOLD",
    "EMBEDDING_DIM",
    "retrieve_context",
    "classify_term",
]
