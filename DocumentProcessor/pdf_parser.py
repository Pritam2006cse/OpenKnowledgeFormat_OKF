from pathlib import Path

from docling.document_converter import DocumentConverter


def pdf_to_markdown(pdf_path: Path) -> str:
    pdf_path = Path(pdf_path)

    if not pdf_path.is_file():
        raise FileNotFoundError(f"PDF not found: {pdf_path}")

    if pdf_path.suffix.lower() != ".pdf":
        raise ValueError("Only PDF files are supported.")

    print("Starting Docling PDF extraction...")
    converter = DocumentConverter()
    result = converter.convert(str(pdf_path))
    markdown = result.document.export_to_markdown()

    if not markdown or not markdown.strip():
        raise ValueError("Docling returned empty Markdown.")

    return markdown.strip() + "\n"
