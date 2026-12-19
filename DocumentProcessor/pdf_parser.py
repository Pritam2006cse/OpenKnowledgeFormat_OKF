import os
import re
import time
from pathlib import Path

from docling.datamodel.base_models import InputFormat
from docling.datamodel.pipeline_options import PdfPipelineOptions
from docling.document_converter import DocumentConverter, PdfFormatOption


def pdf_to_markdown(pdf_path: Path) -> str:
    pdf_path = Path(pdf_path)

    if not pdf_path.is_file():
        raise FileNotFoundError(f"PDF not found: {pdf_path}")

    if pdf_path.suffix.lower() != ".pdf":
        raise ValueError("Only PDF files are supported.")

    # OCR is the slowest step and PDFs with a text layer do not need it.
    # It runs only if little text is found, or when OKF_OCR=1 forces it.
    force_ocr = os.environ.get("OKF_OCR") == "1"
    markdown = _extract(pdf_path, force_ocr)

    if not force_ocr and _text_length(markdown) < 200:
        print("Little text found, retrying with OCR...", flush=True)
        markdown = _extract(pdf_path, True)

    if not _text_length(markdown):
        raise ValueError("Docling returned empty Markdown.")

    return markdown.strip() + "\n"


def _extract(pdf_path: Path, ocr: bool) -> str:
    options = PdfPipelineOptions()
    options.do_ocr = ocr

    converter = DocumentConverter(
        format_options={InputFormat.PDF: PdfFormatOption(pipeline_options=options)}
    )

    started = time.time()
    print(f"Starting Docling PDF extraction (OCR {'on' if ocr else 'off'})...", flush=True)
    markdown = converter.convert(str(pdf_path)).document.export_to_markdown() or ""
    print(f"Extraction took {time.time() - started:.1f}s", flush=True)
    return markdown


def _text_length(markdown: str) -> int:
    # Picture placeholders are comments, not text.
    return len("".join(re.sub(r"<!--.*?-->", "", markdown).split()))
