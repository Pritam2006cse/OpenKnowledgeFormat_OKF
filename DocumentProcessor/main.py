
import json
import re
import sys

from datetime import date, datetime
from pathlib import Path

from pdf_parser import pdf_to_markdown
from concept_builder import build_concepts
from validator import validate_concepts


def extract_publication_date(markdown: str):
    """
    Extract a publication date only when it appears near an
    explicit publication-related label.

    Returns:
        (date_string, date_basis)

    If only a year is available, January 1 is used as a
    placeholder so Java can parse it as an ISO date.
    The date_basis makes clear that only the year is verified.
    """

    patterns = [
        r"(?:publication\s+date|date\s+of\s+publication|published\s+on|published)\s*[:\-]?\s*([^\n]{1,60})",
    ]

    for pattern in patterns:
        matches = re.finditer(
            pattern,
            markdown,
            flags=re.IGNORECASE
        )

        for match in matches:
            value = match.group(1).strip()

            # Try common full-date formats.
            formats = [
                "%Y-%m-%d",
                "%d-%m-%Y",
                "%d/%m/%Y",
                "%m/%d/%Y",
                "%d %B %Y",
                "%d %b %Y",
                "%B %d, %Y",
                "%b %d, %Y",
            ]

            for fmt in formats:
                try:
                    parsed_date = datetime.strptime(
                        value,
                        fmt
                    ).date()

                    return (
                        parsed_date.isoformat(),
                        "pdf_publication_year"
                    )

                except ValueError:
                    continue

            # If the document explicitly mentions only a year,
            # store January 1 as a parsing placeholder.
            year_match = re.search(
                r"\b(19\d{2}|20\d{2})\b",
                value
            )

            if year_match:
                year = year_match.group(1)

                return (
                    f"{year}-01-01",
                    "pdf_publication_year"
                )

    # No explicitly labelled publication date was found.
    return (
        date.today().isoformat(),
        "upload_date_unverified"
    )


def process_pdf(pdf_path: Path, json_path: Path) -> None:

    # Step 1: Extract PDF content as Markdown.
    markdown = pdf_to_markdown(pdf_path)

    # Step 2: Generate concepts from Markdown.
    concepts = build_concepts(markdown)

    # Step 3: Validate generated concepts.
    validate_concepts(markdown, concepts)

    # Step 4: Extract source publication date.
    publication_date, date_basis = extract_publication_date(
        markdown
    )

    # Step 5: Add source metadata to every concept.
    for concept in concepts:

        concept["source_file"] = pdf_path.name

        concept["publication_date"] = publication_date

        concept["date_basis"] = date_basis

    # Step 6: Prepare final JSON.
    result = {
        "markdown": markdown,
        "concepts": concepts,
    }

    # Step 7: Create output directory if necessary.
    json_path.parent.mkdir(
        parents=True,
        exist_ok=True
    )

    # Step 8: Write JSON output.
    json_path.write_text(
        json.dumps(
            result,
            ensure_ascii=False,
            indent=2
        ),
        encoding="utf-8"
    )

    print(f"PDF parsed successfully: {pdf_path.name}")

    print(f"Concepts identified: {len(concepts)}")

    print(f"Publication date: {publication_date}")

    print(f"Date basis: {date_basis}")

    print(f"JSON output: {json_path}")


if __name__ == "__main__":

    if len(sys.argv) != 3:

        print(
            "Usage: python main.py <input.pdf> <output.json>"
        )

        sys.exit(2)

    source = Path(sys.argv[1]).resolve()

    destination = Path(sys.argv[2]).resolve()

    try:

        process_pdf(source, destination)

    except Exception as exc:

        print(
            f"Document processing failed: {exc}",
            file=sys.stderr
        )

        sys.exit(1)
