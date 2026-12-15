
package com.okf;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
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
     * Creates a new version while preserving all previous versions.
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

        // Assign readable numbers to existing versions first.
        migrateExistingVersionNumbers(sourceId);

        String versionId = UUID.randomUUID().toString();
        int versionNumber = getNextVersionNumber(sourceId);

        System.out.println("Updating document: " + sourceFile);
        System.out.println("Version number: " + versionNumber);
        System.out.println("Version ID: " + versionId);

        // CURRENT -> PREVIOUS; PREVIOUS -> ARCHIVED.
        advancePreviousVersions(sourceId);

        for (ConceptDecompositionService.ConceptNote concept : concepts) {
            saveConceptWithSource(
                    concept,
                    sourceId,
                    versionId,
                    versionNumber,
                    sourceFile
            );
        }

        System.out.println("Document update completed: " + sourceFile);
    }

    /**
     * Stable ID based on the original PDF filename.
     */
    private String createSourceId(String sourceFile) throws Exception {

        String normalized = sourceFile.trim().toLowerCase(Locale.ROOT);

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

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
     * CURRENT -> PREVIOUS
     * PREVIOUS -> ARCHIVED
     * ARCHIVED remains ARCHIVED.
     */
    private void advancePreviousVersions(String sourceId)
            throws IOException {

        Pattern pattern = Pattern.compile(
                "(?s)<!-- OKF_SOURCE_START: "
                        + Pattern.quote(sourceId)
                        + " \\| VERSION_ID: ([^|\\s]+)"
                        + " \\| VERSION_NUMBER: (\\d+)"
                        + " \\| STATUS: (CURRENT|PREVIOUS|ARCHIVED)"
                        + " -->\\s*(.*?)"
                        + "<!-- OKF_SOURCE_END: "
                        + Pattern.quote(sourceId)
                        + " -->"
        );

        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(knowledgeDirectory, "*.md")) {

            for (Path file : stream) {

                String content = Files.readString(
                        file,
                        StandardCharsets.UTF_8
                );

                Matcher matcher = pattern.matcher(content);
                StringBuffer updated = new StringBuffer();
                boolean changed = false;

                while (matcher.find()) {

                    String versionId = matcher.group(1);
                    String versionNumber = matcher.group(2);
                    String oldStatus = matcher.group(3);
                    String body = matcher.group(4);

                    String newStatus = switch (oldStatus) {
                        case "CURRENT" -> "PREVIOUS";
                        case "PREVIOUS" -> "ARCHIVED";
                        default -> "ARCHIVED";
                    };

                    body = body.replaceFirst(
                            "(?m)(\\*\\*Version status:\\*\\*\\s*)(CURRENT|PREVIOUS|ARCHIVED)",
                            "$1" + newStatus
                    );

                    String replacement =
                            "<!-- OKF_SOURCE_START: "
                                    + sourceId
                                    + " | VERSION_ID: "
                                    + versionId
                                    + " | VERSION_NUMBER: "
                                    + versionNumber
                                    + " | STATUS: "
                                    + newStatus
                                    + " -->\n"
                                    + body
                                    + "<!-- OKF_SOURCE_END: "
                                    + sourceId
                                    + " -->";

                    matcher.appendReplacement(
                            updated,
                            Matcher.quoteReplacement(replacement)
                    );

                    changed = true;
                }

                matcher.appendTail(updated);

                if (changed) {
                    Files.writeString(
                            file,
                            updated.toString(),
                            StandardCharsets.UTF_8,
                            StandardOpenOption.TRUNCATE_EXISTING
                    );
                }
            }
        }
    }

    /**
     * Saves a concept while associating it with its PDF version.
     */
    private void saveConceptWithSource(
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String versionId,
            int versionNumber,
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
                    versionId,
                    versionNumber,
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
                    "Semantic match: " + similar.file().getFileName()
            );

            appendSourceBlock(
                    similar.file(),
                    concept,
                    sourceId,
                    versionId,
                    versionNumber,
                    sourceFile
            );
            return;
        }

        // New concept.
        writeNewConcept(
                resourceFile,
                concept,
                sourceId,
                versionId,
                versionNumber,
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
            String versionId,
            int versionNumber,
            String sourceFile)
            throws IOException {

        StringBuilder markdown = new StringBuilder();

        markdown.append("---\n");
        markdown.append("type: document\n");
        markdown.append("title: ").append(quote(concept.title())).append("\n");
        markdown.append("description: ")
                .append(quote(concept.description())).append("\n");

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
                        versionId,
                        versionNumber,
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

        System.out.println("Created concept: " + file.getFileName());
    }

    /**
     * Adds a new version's source information to an existing concept.
     */
    private void appendSourceBlock(
            Path file,
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String versionId,
            int versionNumber,
            String sourceFile)
            throws IOException {

        String existing = Files.readString(
                file,
                StandardCharsets.UTF_8
        );

        String sourceBlock = buildSourceBlock(
                concept,
                sourceId,
                versionId,
                versionNumber,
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

        System.out.println("Updated concept: " + file.getFileName());
    }

    /**
     * Builds a source-specific versioned Markdown block.
     */
    private String buildSourceBlock(
            ConceptDecompositionService.ConceptNote concept,
            String sourceId,
            String versionId,
            int versionNumber,
            String sourceFile) {

        StringBuilder block = new StringBuilder();

        block.append("<!-- OKF_SOURCE_START: ")
                .append(sourceId)
                .append(" | VERSION_ID: ")
                .append(versionId)
                .append(" | VERSION_NUMBER: ")
                .append(versionNumber)
                .append(" | STATUS: CURRENT -->\n\n");

        block.append("**Version:** ")
                .append(versionNumber)
                .append("\n\n");

        block.append("## Source Information\n\n");

        block.append("**Source:** ")
                .append(sourceFile)
                .append("\n\n");

        block.append("**Version ID:** ")
                .append(versionId)
                .append("\n\n");

        block.append("**Version status:** CURRENT\n\n");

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
     * Removes generated links before modifying a Markdown document.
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

    /**
     * Returns the next sequential version number for this source.
     */
    private int getNextVersionNumber(String sourceId)
            throws IOException {

        int maxVersion = 0;

        Pattern pattern = Pattern.compile(
                "<!-- OKF_SOURCE_START: "
                        + Pattern.quote(sourceId)
                        + " \\| VERSION_ID: [^|\\s]+"
                        + " \\| VERSION_NUMBER: (\\d+)"
                        + " \\| STATUS: (?:CURRENT|PREVIOUS|ARCHIVED)"
                        + " -->"
        );

        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(knowledgeDirectory, "*.md")) {

            for (Path file : stream) {

                String content = Files.readString(
                        file,
                        StandardCharsets.UTF_8
                );

                Matcher matcher = pattern.matcher(content);

                while (matcher.find()) {
                    maxVersion = Math.max(
                            maxVersion,
                            Integer.parseInt(matcher.group(1))
                    );
                }
            }
        }

        return maxVersion + 1;
    }

    /**
     * Adds version IDs and readable version numbers to older source blocks.
     */
    private void migrateExistingVersionNumbers(String sourceId)
            throws IOException {

        Pattern pattern = Pattern.compile(
                "(?s)<!-- OKF_SOURCE_START: "
                        + Pattern.quote(sourceId)
                        + "(?: \\| VERSION_ID: ([^|\\s]+)"
                        + "(?: \\| VERSION_NUMBER: (\\d+))?"
                        + " \\| STATUS: (CURRENT|PREVIOUS|ARCHIVED))?"
                        + " -->\\s*(.*?)"
                        + "<!-- OKF_SOURCE_END: "
                        + Pattern.quote(sourceId)
                        + " -->"
        );

        Map<String, Integer> versionNumbers = new LinkedHashMap<>();
        Map<String, String> versionStatuses = new LinkedHashMap<>();

        String legacyVersionId = UUID.randomUUID().toString();

        // First pass: collect existing version IDs and numbers.
        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(knowledgeDirectory, "*.md")) {

            for (Path file : stream) {

                String content = Files.readString(
                        file,
                        StandardCharsets.UTF_8
                );

                Matcher matcher = pattern.matcher(content);

                while (matcher.find()) {

                    String versionId = matcher.group(1);
                    String number = matcher.group(2);
                    String status = matcher.group(3);

                    if (versionId == null) {
                        versionId = legacyVersionId;
                        status = "PREVIOUS";
                    }

                    versionStatuses.putIfAbsent(
                            versionId,
                            status == null ? "PREVIOUS" : status
                    );

                    if (number != null) {
                        versionNumbers.put(
                                versionId,
                                Integer.parseInt(number)
                        );
                    }
                }
            }
        }

        // Assign numbers to versions that do not have one.
        List<String> missingNumbers = new ArrayList<>();

        for (String versionId : versionStatuses.keySet()) {
            if (!versionNumbers.containsKey(versionId)) {
                missingNumbers.add(versionId);
            }
        }

        // Older statuses receive numbers first.
        missingNumbers.sort((a, b) ->
                Integer.compare(
                        statusOrder(versionStatuses.get(a)),
                        statusOrder(versionStatuses.get(b))
                )
        );

        int nextNumber = versionNumbers.values().stream()
                .mapToInt(Integer::intValue)
                .max()
                .orElse(0) + 1;

        for (String versionId : missingNumbers) {
            versionNumbers.put(versionId, nextNumber++);
        }

        // Second pass: update the Markdown source blocks.
        try (DirectoryStream<Path> stream =
                     Files.newDirectoryStream(knowledgeDirectory, "*.md")) {

            for (Path file : stream) {

                String content = Files.readString(
                        file,
                        StandardCharsets.UTF_8
                );

                Matcher matcher = pattern.matcher(content);
                StringBuffer updated = new StringBuffer();
                boolean changed = false;

                while (matcher.find()) {

                    String versionId = matcher.group(1);
                    String status = matcher.group(3);
                    String body = matcher.group(4);

                    if (versionId == null) {
                        versionId = legacyVersionId;
                        status = "PREVIOUS";
                    }

                    if (status == null) {
                        status = "PREVIOUS";
                    }

                    int number = versionNumbers.get(versionId);

                    // Replace any existing readable version label.
                    body = body.replaceFirst(
                            "(?m)^\\*\\*Version:\\*\\*.*\\R?",
                            ""
                    );

                    String replacement =
                            "<!-- OKF_SOURCE_START: "
                                    + sourceId
                                    + " | VERSION_ID: "
                                    + versionId
                                    + " | VERSION_NUMBER: "
                                    + number
                                    + " | STATUS: "
                                    + status
                                    + " -->\n"
                                    + "**Version:** "
                                    + number
                                    + "\n\n"
                                    + body
                                    + "<!-- OKF_SOURCE_END: "
                                    + sourceId
                                    + " -->";

                    matcher.appendReplacement(
                            updated,
                            Matcher.quoteReplacement(replacement)
                    );

                    changed = true;
                }

                matcher.appendTail(updated);

                if (changed) {
                    Files.writeString(
                            file,
                            updated.toString(),
                            StandardCharsets.UTF_8,
                            StandardOpenOption.TRUNCATE_EXISTING
                    );
                }
            }
        }
    }

    private int statusOrder(String status) {

        return switch (status) {
            case "ARCHIVED" -> 1;
            case "PREVIOUS" -> 2;
            case "CURRENT" -> 3;
            default -> 2;
        };
    }
}
