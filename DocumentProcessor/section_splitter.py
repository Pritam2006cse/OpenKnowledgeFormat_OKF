import re


HEADING_RE = re.compile(r"^(#{1,6})[ \t]+(.+?)\s*#*\s*$")


def identify_heading(line: str):
    match = HEADING_RE.match(line.strip())
    if not match:
        return None
    return len(match.group(1)), match.group(2).strip()


def build_heading_hierarchy(markdown: str):
    """
    Return a flat list of sections with stable IDs and parent IDs.
    Markdown headings inside fenced code blocks are treated as code,
    not as document structure.
    """
    sections = []
    stack = []
    next_id = 0

    intro = {
        "id": next_id,
        "title": "Introduction",
        "level": 0,
        "parent": None,
        "parent_id": None,
        "content": "",
    }
    sections.append(intro)
    current = intro
    next_id += 1

    buffers = {intro["id"]: []}
    fence_char = None
    fence_length = 0

    for line in markdown.splitlines():
        stripped = line.lstrip()

        fence_match = re.match(r"^(`{3,}|~{3,})", stripped)
        if fence_match:
            marker = fence_match.group(1)
            char = marker[0]
            length = len(marker)

            if fence_char is None:
                fence_char = char
                fence_length = length
            elif char == fence_char and length >= fence_length:
                fence_char = None
                fence_length = 0

            buffers[current["id"]].append(line)
            continue

        if fence_char is not None:
            buffers[current["id"]].append(line)
            continue

        heading = identify_heading(line)
        if heading:
            level, title = heading

            while stack and stack[-1]["level"] >= level:
                stack.pop()

            parent_section = stack[-1] if stack else None
            section = {
                "id": next_id,
                "title": title,
                "level": level,
                "parent": parent_section["title"] if parent_section else None,
                "parent_id": parent_section["id"] if parent_section else None,
                "content": "",
            }
            next_id += 1
            sections.append(section)
            buffers[section["id"]] = []
            stack.append(section)
            current = section
        else:
            buffers[current["id"]].append(line)

    for section in sections:
        section["content"] = "\n".join(buffers[section["id"]]).strip()

    # Remove the synthetic Introduction when it has no content.
    if not intro["content"]:
        sections.remove(intro)

    return sections
