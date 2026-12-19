<!--
Trusted answers about the OKF application itself. The assistant returns these
sections word for word, so update them whenever the app changes.
This file is deliberately outside knowledge/ so it never mixes with user documents.
-->

## overview
### How OKF works
OKF turns your documents into Markdown knowledge that you can browse, search and ask about.

1. **Upload** a PDF on the Upload page.
2. OKF **converts** it to text and splits it into concept notes saved as Markdown.
3. **Knowledge** shows the documents in your library.
4. **Search** finds the most relevant document and passage.
5. **This assistant** answers questions from one Markdown document at a time and names the source.

The AI models run locally through Ollama.

## upload
### How to upload a PDF
1. Open the **Upload** page.
2. Drag a PDF onto the drop area, or click **choose files**.
3. Wait for the file to show as converted. Large or scanned PDFs take longer.
4. Click **Process Knowledge**.

**Note:** the page lists PDF, DOCX, TXT and MD, but conversion currently works for **PDF only**.

## conversion
### How Markdown conversion works
Yes, OKF converts uploaded PDFs to Markdown.

1. A copy of the PDF is saved in the project's `pdfs` folder.
2. **Docling** extracts the text and structure as Markdown. OCR is used when little text is found.
3. The text is split into concept notes by its headings. No AI model rewrites it.
4. Each concept is saved in the `knowledge` folder, or added to a matching file.
5. The search index is rebuilt.

Uploading a PDF with the same filename again adds a new version. The assistant answers from the newest one.

**Note:** in a PDF that mixes typed text and pictures of text, the pictured text may be missed.

## where
### Where to find your converted documents
- In the app, open **Knowledge** and look under **My Library**.
- On disk, they are `.md` files in the project's `knowledge` folder.
- On **Search**, use **Preview Source** on a result to read the Markdown.

**Note:** the Knowledge page currently shows its library only after you have processed an upload in the same browser session. The files are still on disk and searchable.

## search
### How to search your knowledge
1. Open the **Search** page.
2. Type a question or keywords.
3. OKF shows the best matching document with a relevant passage.
4. Use **View Knowledge** or **Preview Source** to read more.

## knowledge
### Using the Knowledge page
The **Knowledge** page lists the documents in your library with their title, description and filename. After you process an upload, it also shows the knowledge items created in that session, which you can filter and inspect.

## semantic-vs-keyword
### Semantic search and keyword search
- **Keyword search** matches the words you type.
- **Semantic search** compares meaning, so it can find a document that uses different wording.

OKF ranks documents mainly by meaning and adds a small bonus when important words from your question appear in a document's title, description or tags. Common words such as "what" and "the" are ignored.

## manage
### Editing or removing documents
The app has no button for editing or deleting library documents yet.

You can edit or delete the `.md` file in the `knowledge` folder, then restart the backend so the search index updates.

## assistant
### About this assistant
- Questions about **OKF itself** are answered from built-in application help.
- Questions about **your knowledge** are answered from the single most relevant Markdown document, and the source is shown.
- If that document does not contain the answer, the assistant says so instead of guessing.
