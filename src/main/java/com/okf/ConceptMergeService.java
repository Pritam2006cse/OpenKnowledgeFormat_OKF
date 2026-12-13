
package com.okf;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ConceptMergeService {

    private static final double SIMILARITY_THRESHOLD = 0.90;

    private final Path knowledgeDirectory = Path.of("knowledge");

    private final ConceptSimilarityService conceptSimilarityService;

    public ConceptMergeService(
            ConceptSimilarityService conceptSimilarityService) {

        this.conceptSimilarityService = conceptSimilarityService;
    }

    /**
     * Main entry point for updating a document.
     */
    public synchronized void replaceDocumentVersion(
            String sourceFile,
            List<ConceptDecompositionService.ConceptNote> concepts)
            throws Exception {

        if (sourceFile == null || sourceFile.isBlank()) {
            throw new IOException("Source filename is missing.");
        }

        if (concepts == null || concepts.isEmpty()) {
            throw new IOException("No concepts received.");
        }

        Files.createDirectories(knowledgeDirectory);

        String sourceId = createSourceId(sourceFile);

        System.out.println("==================================");
        System.out.println("Updating document: " + sourceFile);
        System.out.println("Document ID: " + sourceId);
        System.out.println("==================================");

        // Step 1: Remove previous contributions from this PDF.
        removePreviousVersion(sourceId);

        // Step 2: Save all concepts from the latest PDF.
        for (ConceptDecompositionService.ConceptNote concept : concepts) {

            saveConceptWithSource(concept, sourceId, sourceFile);
        }

        System.out.println(
                "Document update completed: " + sourceFile
        );
    }

    /**
     * Generates a stable ID using the original filename.
     */
    private String createSourceId(String sourceFile) throws Exception {

        String normalized = sourceFile
                .trim()
                .toLowerCase(Locale.ROOT);

        MessageDigest digest =
                MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                normalized.getBytes(StandardCharsets.UTF_8)
        );

        StringBuilder result = new StringBuilder();

        for (byte b : hash) {
            result.append(String.format("%02x", b));
        }

        return result.toString();
    }

    /**
     * Removes all previous contributions from the given document.
     */
    private void removePreviousVersion(String sourceId)
            throws IOException {

        if (!Files.exists(knowledgeDirectory)) {
            return;
        }

        Pattern sourcePattern = Pattern.compile(
                "(?s)<!-- OKF_SOURCE_START: "
                        + Pattern.quote(sourceId)
                        + " -->.*?<!-- OKF_SOURCE_END: "
                        + Pattern.quote(sourceId)
                        + " -->"
        );

        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(
                             knowledgeDirectory,
                             "*.md")) {

            for (Path file : stream) {

                String content = Files.readString(
                        file,
                        StandardCharsets.UTF_8
                );

                Matcher matcher = sourcePattern.matcher(content);

                if (!matcher.find()) {
                    continue;
                }

                String updated = matcher.replaceAll("");

                updated = removeAutoLinkBlock(updated).trim();

                String body = removeYamlFrontMatter(updated).trim();

                // Delete files that have no remaining knowledge.
                if (body.isBlank()) {

                    Files.deleteIfExists(file);

                    System.out.println(
                            "Deleted obsolete concept: "
                                    + file.getFileName()
                    );

                } else {

                    Files.writeString(
                            file,
                            updated + System.lineSeparator(),
                            StandardCharsets.UTF_8,
                            StandardOpenOption.TRUNCATE_EXISTING
                    );

                    System.out.println(
                            "Removed previous source contribution from: "
                                    + file.getFileName()
                    );
                }
            }
        }
    }

    /**
     * Saves a concept while associating it with its source PDF.
     */
    private void saveConceptWithSource(
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String sourceFile)
            throws Exception {

        String resource = sanitizeResource(concept.resource());

        if (resource.isBlank()) {
            throw new IOException("Invalid concept resource.");
        }

        Path resourceFile =
                knowledgeDirectory.resolve(resource + ".md");

        // Exact resource match.
        if (Files.exists(resourceFile)) {

            appendSourceBlock(
                    resourceFile,
                    concept,
                    sourceId,
                    sourceFile
            );

            return;
        }

        // Semantic similarity match.
        ConceptSimilarityService.SimilarConcept similar =
                conceptSimilarityService.findSimilarConcept(concept);

        if (similar != null
                && similar.similarity() >= SIMILARITY_THRESHOLD) {

            System.out.println(
                    "Semantic match: "
                            + similar.file().getFileName()
            );

            appendSourceBlock(
                    similar.file(),
                    concept,
                    sourceId,
                    sourceFile
            );

            return;
        }

        // New concept.
        writeNewConcept(
                resourceFile,
                concept,
                sourceId,
                sourceFile
        );
    }

    /**
     * Creates a new Markdown concept.
     */
    private void writeNewConcept(
            Path file,
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String sourceFile)
            throws IOException {

        StringBuilder markdown = new StringBuilder();

        markdown.append("---\n");
        markdown.append("type: document\n");
        markdown.append("title: ").append(quote(concept.title())).append("\n");
        markdown.append("description: ").append(quote(concept.description())).append("\n");

        markdown.append("tags:\n");

        if (concept.tags() != null) {

            for (String tag : concept.tags()) {

                if (tag != null && !tag.isBlank()) {

                    markdown.append("  - ")
                            .append(quote(tag))
                            .append("\n");
                }
            }
        }

        markdown.append("resource: ")
                .append(quote(sanitizeResource(concept.resource())))
                .append("\n");

        markdown.append("timestamp: ")
                .append(quote(java.time.LocalDate.now().toString()))
                .append("\n");

        markdown.append("---\n\n");

        markdown.append(
                buildSourceBlock(
                        concept,
                        sourceId,
                        sourceFile
                )
        );

        Files.writeString(
                file,
                markdown.toString(),
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        );

        System.out.println(
                "Created concept: " + file.getFileName()
        );
    }

    /**
     * Adds source information to an existing concept.
     */
    private void appendSourceBlock(
            Path file,
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String sourceFile)
            throws IOException {

        String existing = Files.readString(
                file,
                StandardCharsets.UTF_8
        );

        String sourceBlock = buildSourceBlock(
                concept,
                sourceId,
                sourceFile
        );

        String updated = removeAutoLinkBlock(existing).stripTrailing()
                + "\n\n"
                + sourceBlock
                + "\n";

        Files.writeString(
                file,
                updated,
                StandardCharsets.UTF_8,
                StandardOpenOption.TRUNCATE_EXISTING
        );

        System.out.println(
                "Updated concept: " + file.getFileName()
        );
    }

    /**
     * Builds a source-specific Markdown block.
     */
    private String buildSourceBlock(
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String sourceFile) {

        StringBuilder block = new StringBuilder();

        block.append("<!-- OKF_SOURCE_START: ")
                .append(sourceId)
                .append(" -->\n");

        block.append("## Source Information\n\n");

        block.append("**Source:** ")
                .append(sourceFile)
                .append("\n\n");

        block.append("**Publication date:** ")
                .append(safeValue(concept.publication_date()))
                .append("\n\n");

        block.append("**Date basis:** ")
                .append(safeValue(concept.date_basis()))
                .append("\n\n");

        String content = removeYamlFrontMatter(
                concept.content() == null ? "" : concept.content()
        );

        block.append(content.trim());

        block.append("\n\n<!-- OKF_SOURCE_END: ")
                .append(sourceId)
                .append(" -->");

        return block.toString();
    }

    /**
     * Removes YAML frontmatter.
     */
    private String removeYamlFrontMatter(String content) {

        String normalized = content.trim();

        if (!normalized.startsWith("---")) {
            return normalized;
        }

        String[] lines = normalized.split("\\R", -1);

        int closingIndex = -1;

        for (int i = 1; i < lines.length; i++) {

            if (lines[i].trim().equals("---")
                    || lines[i].trim().equals("...")) {

                closingIndex = i;
                break;
            }
        }

        if (closingIndex == -1) {
            return normalized;
        }

        StringBuilder result = new StringBuilder();

        for (int i = closingIndex + 1; i < lines.length; i++) {

            result.append(lines[i]);

            if (i < lines.length - 1) {
                result.append("\n");
            }
        }

        return result.toString().trim();
    }

    /**
     * Removes generated Markdown links before modifying a document.
     */
    private String removeAutoLinkBlock(String content) {

        String startMarker = "<!-- OKF_AUTO_LINKS_START -->";
        String endMarker = "<!-- OKF_AUTO_LINKS_END -->";

        int start = content.indexOf(startMarker);

        if (start == -1) {
            return content;
        }

        int end = content.indexOf(endMarker, start);

        if (end == -1) {
            return content;
        }

        end += endMarker.length();

        return (
                content.substring(0, start)
                        + content.substring(end)
        ).trim();
    }

    private String sanitizeResource(String resource) {

        if (resource == null) {
            return "";
        }

        return resource.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9_]+", "_")
                .replaceAll("_+", "_")
                .replaceAll("^_+|_+$", "");
    }

    private String safeValue(String value) {

        return value == null || value.isBlank()
                ? "UNKNOWN"
                : value;
    }

    private String quote(String value) {

        if (value == null) {
            return "\"\"";
        }

        return "\""
                + value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", " ")
                .replace("\r", " ")
                + "\"";
    }
}
