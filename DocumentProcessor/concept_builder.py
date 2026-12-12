import re
from collections import defaultdict

from section_splitter import build_heading_hierarchy


GENERIC_HEADINGS = {
    "introduction", "overview", "background", "summary", "conclusion",
    "advantages", "disadvantages", "applications", "features",
    "characteristics", "examples", "types", "classification",
    "working", "working principle", "process", "steps", "components",
    "uses", "limitations", "benefits", "drawbacks", "objectives",
    "purpose", "definition", "history", "properties", "architecture",
    "structure", "implementation", "procedure", "notes", "references",
    "further reading", "key points",
}

STOP_WORDS = {
    "about", "after", "also", "among", "because", "between", "could",
    "from", "have", "into", "more", "most", "other", "over", "such",
    "than", "that", "their", "there", "these", "this", "those", "through",
    "under", "using", "very", "what", "when", "where", "which", "while",
    "with", "would", "your", "the", "and", "for", "are", "was", "were",
    "has", "had", "its", "can", "may", "not", "but", "all", "any",
    "one", "two", "how", "why", "who", "then", "them", "they", "you",
}


def _slug(value: str) -> str:
    slug = re.sub(r"[^a-z0-9]+", "_", value.lower()).strip("_")
    return slug or "knowledge_concept"


def _description(title: str, content: str, parent: str | None) -> str:
    text = re.sub(r"(?m)^#{1,6}\s+", "", content).strip()
    text = re.sub(r"\s+", " ", text)
    sentence = re.split(r"(?<=[.!?])\s+", text, maxsplit=1)[0][:240].strip()
    if parent:
        prefix = f"{title} is discussed under {parent}."
        return f"{prefix} {sentence}".strip()
    return sentence or f"Knowledge note about {title}."


def _tags(title: str, content: str) -> list[str]:
    words = re.findall(r"[A-Za-z][A-Za-z0-9_-]{2,}", f"{title} {content}".lower())
    counts = defaultdict(int)
    for word in words:
        if word not in STOP_WORDS:
            counts[word] += 1

    result = []
    for word in re.findall(r"[A-Za-z][A-Za-z0-9_-]{2,}", title.lower()):
        if word not in STOP_WORDS and word not in result:
            result.append(word)

    for word, _ in sorted(counts.items(), key=lambda item: (-item[1], item[0])):
        if word not in result:
            result.append(word)
        if len(result) >= 8:
            break
    return result[:8]


def _is_concept(section: dict) -> bool:
    if section["level"] < 2:
        return False
    normalized = re.sub(r"[^a-z0-9 ]", "", section["title"].lower()).strip()
    return normalized not in GENERIC_HEADINGS


def build_concepts(markdown: str) -> list[dict]:
    sections = build_heading_hierarchy(markdown)
    if not sections:
        raise ValueError("No readable content was extracted from the PDF.")

    by_id = {section["id"]: {**section, "children": []} for section in sections}
    roots = []

    for section in sections:
        node = by_id[section["id"]]
        parent_id = section["parent_id"]
        if parent_id is not None and parent_id in by_id:
            by_id[parent_id]["children"].append(node)
        else:
            roots.append(node)

    candidates = [by_id[s["id"]] for s in sections if _is_concept(s)]
    assigned_section_ids = set()
    concepts = []
    used_resources = set()

    def collect_generic_descendants(node, parts):
        for child in node["children"]:
            if _is_concept(child):
                # A meaningful child becomes its own note.
                continue
            if child["content"]:
                parts.append(f"### {child['title']}\n\n{child['content']}")
                assigned_section_ids.add(child["id"])
            collect_generic_descendants(child, parts)

    for node in candidates:
        parts = []
        if node["content"]:
            parts.append(node["content"])
            assigned_section_ids.add(node["id"])

        collect_generic_descendants(node, parts)
        content = "\n\n".join(part for part in parts if part.strip()).strip()
        if not content:
            continue

        title = node["title"].strip()
        parent_title = node["parent"]
        resource_base = _slug(title)
        resource = resource_base
        suffix = 2
        while resource in used_resources:
            resource = f"{resource_base}_{suffix}"
            suffix += 1
        used_resources.add(resource)

        context = f"**Parent concept:** {parent_title}\n\n" if parent_title else ""
        body = f"# {title}\n\n{context}{content}".strip()

        concepts.append({
            "_section_id": node["id"],
            "resource": resource,
            "title": title,
            "description": _description(title, body, parent_title),
            "tags": _tags(title, body),
            "content": body,
        })

    # Preserve content belonging to document-title/context headings (for
    # example, the paragraph under # Chapter before the first ## heading).
    # Attach it to the first generated concept rather than dropping it.
    unassigned = [
        section for section in sections
        if section["content"].strip() and section["id"] not in assigned_section_ids
    ]

    if not concepts:
        title = next(
            (section["title"] for section in sections if section["level"] == 1),
            "Imported Document",
        )
        full_text = "\n\n".join(s["content"] for s in sections if s["content"].strip())
        body = f"# {title}\n\n{full_text}".strip()
        concepts.append({
            "_section_id": 0,
            "resource": _slug(title),
            "title": title,
            "description": _description(title, body, None),
            "tags": _tags(title, body),
            "content": body,
        })
    elif unassigned:
        first = concepts[0]
        context_text = "\n\n".join(
            f"### {section['title']}\n\n{section['content']}"
            for section in unassigned
        )
        first["content"] = f"{first['content']}\n\n{context_text}".strip()
        first["description"] = _description(
            first["title"], first["content"], None
        )
        first["tags"] = _tags(first["title"], first["content"])

    concepts.sort(key=lambda item: item["_section_id"])
    for concept in concepts:
        concept.pop("_section_id", None)

    return concepts
