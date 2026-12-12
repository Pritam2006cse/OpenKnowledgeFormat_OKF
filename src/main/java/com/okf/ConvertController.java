package com.okf;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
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
    public ResponseEntity<?> convertPdf(@RequestParam("file") MultipartFile file) {
        Path savedPdf = null;

        try {
            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest().body("File is empty.");
            }

            String originalName = file.getOriginalFilename();
            if (originalName == null || !originalName.toLowerCase().endsWith(".pdf")) {
                return ResponseEntity.badRequest().body("Please upload a PDF file.");
            }

            String baseName = originalName
                    .replaceFirst("[.][^.]+$", "")
                    .replaceAll("[^a-zA-Z0-9_-]", "_");

            Path projectDirectory = Path.of("").toAbsolutePath().normalize();
            Path pdfDirectory = projectDirectory.resolve("pdfs");
            Files.createDirectories(pdfDirectory);

            // Unique filename prevents a new upload from overwriting an earlier PDF.
            savedPdf = pdfDirectory.resolve(
                    baseName + "_" + UUID.randomUUID().toString().substring(0, 8) + ".pdf"
            );
            file.transferTo(savedPdf);

            System.out.println("Received PDF: " + savedPdf);

            ConceptDecompositionService.ProcessedDocument result =
                    conceptDecompositionService.processPdf(savedPdf);

            int savedCount = 0;
            for (ConceptDecompositionService.ConceptNote concept : result.concepts()) {
                conceptMergeService.saveOrMerge(concept);
                savedCount++;
            }

            searchService.reloadIndex();

            return ResponseEntity.ok(
                    new ConvertResponse(
                            "Document processed successfully. " + savedCount + " concept(s) processed.",
                            result.markdown(),
                            savedCount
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

        public ConvertResponse(String markdownName, String markdown, int conceptCount) {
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
