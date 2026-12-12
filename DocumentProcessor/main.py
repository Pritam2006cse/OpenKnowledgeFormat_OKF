import json
import sys
from pathlib import Path

from pdf_parser import pdf_to_markdown
from concept_builder import build_concepts
from validator import validate_concepts


def process_pdf(pdf_path: Path, json_path: Path) -> None:
    markdown = pdf_to_markdown(pdf_path)
    concepts = build_concepts(markdown)
    validate_concepts(markdown, concepts)

    result = {
        "markdown": markdown,
        "concepts": concepts,
    }

    json_path.parent.mkdir(parents=True, exist_ok=True)
    json_path.write_text(
        json.dumps(result, ensure_ascii=False, indent=2),
        encoding="utf-8",
    )

    print(f"PDF parsed successfully: {pdf_path.name}")
    print(f"Concepts identified: {len(concepts)}")
    print(f"JSON output: {json_path}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        print("Usage: python main.py <input.pdf> <output.json>")
        sys.exit(2)

    source = Path(sys.argv[1]).resolve()
    destination = Path(sys.argv[2]).resolve()

    try:
        process_pdf(source, destination)
    except Exception as exc:
        print(f"Document processing failed: {exc}", file=sys.stderr)
        sys.exit(1)
