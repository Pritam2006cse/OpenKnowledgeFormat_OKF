
package com.okf;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@CrossOrigin(origins = "http://localhost:8081")
public class ConvertController {

    private final SearchService searchService;
    private final ConceptDecompositionService conceptDecompositionService;
    private final ConceptMergeService conceptMergeService;

    public ConvertController(
            SearchService searchService,
            ConceptDecompositionService conceptDecompositionService,
            ConceptMergeService conceptMergeService) {

        this.searchService = searchService;
        this.conceptDecompositionService = conceptDecompositionService;
        this.conceptMergeService = conceptMergeService;
    }

    @PostMapping("/convert")
    public ResponseEntity<?> convertPdf(
            @RequestParam("file") MultipartFile file) {

        Path savedPdf = null;

        try {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body("File is empty.");
            }

            String originalName = file.getOriginalFilename();

            if (originalName == null
                    || !originalName.toLowerCase().endsWith(".pdf")) {

                return ResponseEntity.badRequest()
                        .body("Please upload a PDF file.");
            }

            // Extract the original filename safely.
            String sourceFileName = originalName
                    .replace("\\", "/");

            sourceFileName = sourceFileName.substring(
                    sourceFileName.lastIndexOf("/") + 1
            );

            String baseName = sourceFileName
                    .replaceFirst("[.][^.]+$", "")
                    .replaceAll("[^a-zA-Z0-9_-]", "_");

            Path projectDirectory =
                    Path.of("").toAbsolutePath().normalize();

            Path pdfDirectory =
                    projectDirectory.resolve("pdfs");

            Files.createDirectories(pdfDirectory);

            // Keep physical uploads separate.
            String uniqueName = baseName + "_"
                    + UUID.randomUUID().toString().substring(0, 8)
                    + ".pdf";

            savedPdf = pdfDirectory.resolve(uniqueName);

            file.transferTo(savedPdf);

            System.out.println("Received PDF: " + savedPdf);
            System.out.println("Original document identity: " + sourceFileName);

            // Process PDF.
            ConceptDecompositionService.ProcessedDocument result =
                    conceptDecompositionService.processPdf(savedPdf);

            // Replace generated source filename with original filename.
            List<ConceptDecompositionService.ConceptNote> updatedConcepts =
                    new ArrayList<>();

            for (ConceptDecompositionService.ConceptNote concept
                    : result.concepts()) {

                updatedConcepts.add(
                        new ConceptDecompositionService.ConceptNote(
                                concept.resource(),
                                concept.title(),
                                concept.description(),
                                concept.tags(),
                                concept.content(),
                                sourceFileName,
                                concept.publication_date(),
                                concept.date_basis()
                        )
                );
            }

            // Replace the previous version of this document.
            conceptMergeService.replaceDocumentVersion(
                    sourceFileName,
                    updatedConcepts
            );

            // Rebuild keyword and semantic indexes.
            searchService.reloadIndex();

            return ResponseEntity.ok(
                    new ConvertResponse(
                            "Document processed and updated successfully. "
                                    + updatedConcepts.size()
                                    + " concept(s) processed.",
                            result.markdown(),
                            updatedConcepts.size()
                    )
            );

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity.internalServerError()
                    .body("Document processing error: " + e.getMessage());
        }
    }

    public static class ConvertResponse {

        private final String markdownName;
        private final String markdown;
        private final int conceptCount;

        public ConvertResponse(
                String markdownName,
                String markdown,
                int conceptCount) {

            this.markdownName = markdownName;
            this.markdown = markdown;
            this.conceptCount = conceptCount;
        }

        public String getMarkdownName() {
            return markdownName;
        }

        public String getMarkdown() {
            return markdown;
        }

        public int getConceptCount() {
            return conceptCount;
        }
    }
}
