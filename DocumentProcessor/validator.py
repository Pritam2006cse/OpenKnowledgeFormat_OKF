import re

from section_splitter import build_heading_hierarchy


def _normalize(text: str) -> str:
    return re.sub(r"\s+", " ", text or "").strip().lower()


def validate_concepts(source_markdown: str, concepts: list[dict]) -> None:
    if not concepts:
        raise ValueError("Concept builder returned no concepts.")

    resources = set()
    for index, concept in enumerate(concepts, start=1):
        required = ("resource", "title", "description", "tags", "content")
        missing = [key for key in required if key not in concept]
        if missing:
            raise ValueError(f"Concept {index} is missing fields: {missing}")
        if not concept["resource"] or not concept["title"] or not concept["content"].strip():
            raise ValueError(f"Concept {index} contains an empty required value.")
        if concept["resource"] in resources:
            raise ValueError(f"Duplicate resource identifier: {concept['resource']}")
        resources.add(concept["resource"])

    combined = _normalize("\n".join(c["content"] for c in concepts))
    source_sections = build_heading_hierarchy(source_markdown)

    # Every non-empty section body must appear in the generated notes.
    # Count repeated identical blocks as well, so repeated source passages
    # cannot silently disappear during concept construction.
    required_counts = {}
    for section in source_sections:
        block = _normalize(section["content"])
        if block:
            required_counts[block] = required_counts.get(block, 0) + 1

    for block, required_count in required_counts.items():
        actual_count = combined.count(block)
        if actual_count < required_count:
            raise ValueError(
                "Content preservation check failed: one or more extracted "
                "sections are missing from the generated concepts."
            )
