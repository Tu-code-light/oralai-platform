"""Parse ISTQB CTFL Glossary v4.0.1 (PDF/HTML/TXT) into standardized JSON.

Uses only the Python standard library for TXT and HTML inputs. For PDF input,
uses ``pypdf`` if installed in the active environment (without modifying
``ai-core/requirements.txt``).

Usage:
    python ai-core/scripts/parse_istqb_glossary.py --input path/to/glossary.pdf
    python ai-core/scripts/parse_istqb_glossary.py --input path/to/glossary.html --output ai-core/data/processed/istqb_glossary_v4_0_1.json
"""

from __future__ import annotations

import argparse
import html
import json
import re
import sys
from collections import Counter
from html.parser import HTMLParser
from pathlib import Path
from typing import Iterable

DEFAULT_OUTPUT = Path("ai-core/data/processed/istqb_glossary_v4_0_1.json")

CATEGORIES = (
    "Testing Techniques",
    "Test Levels/Phases",
    "Test Artifacts/Work Products",
    "Defect & Execution Management",
    "Quality Types/Metrics",
)

# Keyword heuristics mapped to the 5 standardized ISTQB project categories.
CATEGORY_KEYWORDS: dict[str, tuple[str, ...]] = {
    "Testing Techniques": (
        "equivalence",
        "boundary value",
        "decision table",
        "state transition",
        "use case",
        "white-box",
        "black-box",
        "experience-based",
        "error guessing",
        "exploratory",
        "checklist-based",
        "branch coverage",
        "statement coverage",
        "pairwise",
        "mutation",
        "fuzz",
        "static analysis",
        "review",
        "inspection",
        "walkthrough",
        "technique",
    ),
    "Test Levels/Phases": (
        "component test",
        "unit test",
        "integration test",
        "system test",
        "acceptance test",
        "alpha test",
        "beta test",
        "regression",
        "confirmation",
        "re-test",
        "retest",
        "test level",
        "test phase",
        "test planning",
        "test analysis",
        "test design",
        "test implementation",
        "test execution",
        "test completion",
        "smoke test",
        "sanity test",
    ),
    "Test Artifacts/Work Products": (
        "test plan",
        "test case",
        "test script",
        "test charter",
        "test suite",
        "test condition",
        "test basis",
        "test data",
        "test log",
        "test summary",
        "test report",
        "testware",
        "work product",
        "artifact",
        "traceability matrix",
        "oracle",
        "stub",
        "driver",
        "mock",
        "test harness",
    ),
    "Defect & Execution Management": (
        "defect",
        "bug",
        "failure",
        "error",
        "fault",
        "root cause",
        "incident",
        "severity",
        "priority",
        "triage",
        "risk",
        "entry criteria",
        "exit criteria",
        "definition of done",
        "definition of ready",
        "test manager",
        "test environment",
        "test execution",
        "configuration management",
        "status",
    ),
    "Quality Types/Metrics": (
        "quality",
        "metric",
        "coverage",
        "efficiency",
        "reliability",
        "usability",
        "maintainability",
        "portability",
        "security",
        "performance",
        "load test",
        "stress test",
        "scalability",
        "accessibility",
        "compatibility",
        "functional",
        "non-functional",
        "availability",
        "iso",
        "kpi",
    ),
}

DEFAULT_CATEGORY = "Testing Techniques"

# Regex patterns for plain-text "Term: Definition" or "Term - Definition" entries.
LINE_ENTRY_RE = re.compile(r"^(?P<term>[A-Za-z][A-Za-z0-9\s\-/'()]{1,80}?)\s*[:–—-]\s+(?P<definition>.+)$")


class _SimpleHTMLTextExtractor(HTMLParser):
    """Extract readable text from HTML while inserting line breaks for block tags."""

    _BLOCK_TAGS = {"p", "div", "br", "li", "tr", "dt", "dd", "h1", "h2", "h3", "h4"}

    def __init__(self) -> None:
        super().__init__()
        self._parts: list[str] = []
        self._skip = False

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        if tag in {"script", "style"}:
            self._skip = True
        elif tag in self._BLOCK_TAGS:
            self._parts.append("\n")

    def handle_endtag(self, tag: str) -> None:
        if tag in {"script", "style"}:
            self._skip = False
        elif tag in self._BLOCK_TAGS:
            self._parts.append("\n")

    def handle_data(self, data: str) -> None:
        if not self._skip:
            self._parts.append(data)

    def get_text(self) -> str:
        return html.unescape("".join(self._parts))


def clean_text(value: str) -> str:
    """Normalize whitespace, remove stray control characters, and fix broken line wraps."""
    text = value.replace("\r\n", "\n").replace("\r", "\n")
    # Remove soft hyphens and zero-width characters commonly found in PDFs.
    text = re.sub(r"[\u00ad\u200b\u200c\u200d\ufeff]", "", text)
    # Re-join words split across lines with a hyphen: "equiva-\nlence" -> "equivalence".
    text = re.sub(r"(\w)-\s*\n\s*(\w)", r"\1\2", text)
    # Collapse remaining whitespace and newlines.
    text = re.sub(r"\s+", " ", text)
    return text.strip()


def classify_category(term: str, definition: str) -> str:
    """Assign a term to one of the 5 standardized ISTQB project categories."""
    haystack = f"{term} {definition}".lower()
    best_category = DEFAULT_CATEGORY
    best_score = 0

    for category, keywords in CATEGORY_KEYWORDS.items():
        score = sum(1 for kw in keywords if kw in haystack)
        if score > best_score:
            best_score = score
            best_category = category

    return best_category


def read_input_text(input_path: Path) -> str:
    """Read raw text from a TXT, HTML, or PDF file."""
    suffix = input_path.suffix.lower()

    if suffix in {".txt", ".md"}:
        return input_path.read_text(encoding="utf-8", errors="replace")

    if suffix in {".html", ".htm"}:
        raw_html = input_path.read_text(encoding="utf-8", errors="replace")
        parser = _SimpleHTMLTextExtractor()
        parser.feed(raw_html)
        return parser.get_text()

    if suffix == ".pdf":
        try:
            from pypdf import PdfReader  # type: ignore[import-not-found]
        except ImportError as exc:
            raise RuntimeError(
                "De doc file PDF can cai them 'pypdf' trong moi truong chay script "
                "(vi du: pip install pypdf), hoac chuyen file sang TXT/HTML truoc khi chay."
            ) from exc

        reader = PdfReader(str(input_path))
        pages = [page.extract_text() or "" for page in reader.pages]
        return "\n".join(pages)

    raise ValueError(f"Dinh dang file khong duoc ho tro: '{suffix}'. Ho tro: .pdf, .html, .htm, .txt, .md")


def extract_entries_from_text(raw_text: str) -> list[tuple[str, str]]:
    """Extract (term, definition) pairs from line-oriented glossary text."""
    entries: list[tuple[str, str]] = []
    current_term: str | None = None
    current_def_parts: list[str] = []

    def flush() -> None:
        nonlocal current_term, current_def_parts
        if current_term and current_def_parts:
            term = clean_text(current_term)
            definition = clean_text(" ".join(current_def_parts))
            if term and definition:
                entries.append((term, definition))
        current_term = None
        current_def_parts = []

    for raw_line in raw_text.splitlines():
        line = raw_line.strip()
        if not line:
            flush()
            continue

        match = LINE_ENTRY_RE.match(line)
        if match:
            flush()
            current_term = match.group("term")
            current_def_parts = [match.group("definition")]
        elif current_term is not None:
            current_def_parts.append(line)

    flush()
    return entries


def build_glossary_records(entries: Iterable[tuple[str, str]]) -> tuple[list[dict[str, str]], int]:
    """Deduplicate entries (case-insensitive) and attach standardized category."""
    seen: set[str] = set()
    records: list[dict[str, str]] = []
    duplicates = 0

    for raw_term, raw_def in entries:
        term = clean_text(raw_term)
        definition = clean_text(raw_def)
        if not term or not definition:
            continue

        key = term.lower()
        if key in seen:
            duplicates += 1
            continue

        seen.add(key)
        records.append(
            {
                "term": term,
                "definition": definition,
                "category": classify_category(term, definition),
            }
        )

    return records, duplicates


def print_summary(records: list[dict[str, str]], duplicates: int, output_path: Path) -> None:
    counts = Counter(item["category"] for item in records)
    print("=== ISTQB Glossary v4.0.1 Parser Summary ===")
    print(f"Output file        : {output_path}")
    print(f"Total unique terms : {len(records)}")
    print(f"Duplicates skipped : {duplicates}")
    print("Category breakdown :")
    for category in CATEGORIES:
        print(f"  - {category}: {counts.get(category, 0)}")


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Parse ISTQB Glossary v4.0.1 (PDF/HTML/TXT) into standardized JSON."
    )
    parser.add_argument(
        "--input",
        required=True,
        type=Path,
        help="Duong dan toi file nguon ISTQB Glossary (.pdf, .html, .txt).",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=DEFAULT_OUTPUT,
        help=f"Duong dan file JSON dau ra (mac dinh: {DEFAULT_OUTPUT}).",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)
    if not args.input.exists():
        print(f"ERROR: Khong tim thay file nguon: {args.input}", file=sys.stderr)
        return 1

    try:
        raw_text = read_input_text(args.input)
    except (RuntimeError, ValueError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        return 1

    entries = extract_entries_from_text(raw_text)
    records, duplicates = build_glossary_records(entries)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(
        json.dumps(records, ensure_ascii=False, indent=2) + "\n",
        encoding="utf-8",
    )

    print_summary(records, duplicates, args.output)
    return 0


if __name__ == "__main__":
    sys.exit(main())
