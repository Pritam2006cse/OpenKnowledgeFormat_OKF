
package com.okf;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MarkdownContextService {

    private static final Path KNOWLEDGE_DIR =
            Paths.get("knowledge").toAbsolutePath().normalize();

    private static final String START =
            "<!-- OKF_AUTO_LINKS_START -->";

    private static final String END =
            "<!-- OKF_AUTO_LINKS_END -->";

    private static final int MAX_RELATED_FILES = 3;
    private static final int MAX_PASSAGE_CHARS = 1800;
    private static final int MAX_SELECTED_PASSAGES = 4;
    private static final int MAX_RELATED_PASSAGES = 2;

    private static final Pattern MARKDOWN_LINK =
            Pattern.compile("\\[[^\\]]+\\]\\(([^)]+\\.md)\\)");

    /*
     * Supports:
     * 1. Versioned source blocks with VERSION_NUMBER.
     * 2. Older versioned blocks without VERSION_NUMBER.
     * 3. Old source blocks created before versioning.
     */
    private static final Pattern SOURCE_BLOCK =
            Pattern.compile(
                    "(?s)<!-- OKF_SOURCE_START: ([a-fA-F0-9]+)"
                            + "(?: \\| VERSION_ID: ([^|\\s]+)"
                            + "(?: \\| VERSION_NUMBER: \\d+)?"
                            + " \\| STATUS: (CURRENT|PREVIOUS|ARCHIVED))?"
                            + " -->(.*?)"
                            + "<!-- OKF_SOURCE_END: \\1 -->"
            );

    public String buildContext(
            String selectedName,
            String question) throws IOException {

        Path selectedFile = resolveMarkdown(selectedName);

        List<String> questionTerms =
                new ArrayList<>(
                        new LinkedHashSet<>(
                                TextPreprocessor.process(question)
                        )
                );

        if (questionTerms.isEmpty()) {
            return "";
        }

        /*
         * Step 1: Collect the selected Markdown document
         * and its already-generated linked documents.
         */
        List<Path> candidateFiles = new ArrayList<>();
        candidateFiles.add(selectedFile);

        String selectedContent = Files.readString(
                selectedFile,
                StandardCharsets.UTF_8
        );

        List<String> relatedNames =
                extractGeneratedLinks(selectedContent);

        int relatedCount = 0;

        for (String relatedName : relatedNames) {

            if (relatedCount >= MAX_RELATED_FILES) {
                break;
            }

            if (relatedName.equals(
                    selectedFile.getFileName().toString())) {
                continue;
            }

            try {
                Path relatedFile = resolveMarkdown(relatedName);

                if (!candidateFiles.contains(relatedFile)) {
                    candidateFiles.add(relatedFile);
                    relatedCount++;
                }

            } catch (IOException | IllegalArgumentException e) {
                // Ignore invalid or missing generated links.
            }
        }

        /*
         * Step 2: Read source blocks from all candidate files.
         * Group them by stable sourceId.
         */
        Map<String, List<SourceBlockRef>> currentVersions =
                new LinkedHashMap<>();

        Map<String, List<SourceBlockRef>> previousVersions =
                new LinkedHashMap<>();

        Map<Path, String> documentContents = new LinkedHashMap<>();

        for (Path file : candidateFiles) {

            String content = Files.readString(
                    file,
                    StandardCharsets.UTF_8
            );

            documentContents.put(file, content);

            Matcher matcher = SOURCE_BLOCK.matcher(content);

            while (matcher.find()) {

                String sourceId = matcher.group(1);
                String versionId = matcher.group(2);
                String status = matcher.group(3);
                String body = matcher.group(4);

                SourceBlockRef block = new SourceBlockRef(
                        file,
                        sourceId,
                        versionId,
                        body
                );

                /*
                 * Old blocks without version metadata are treated
                 * as current until that PDF is uploaded again.
                 */
                if (status == null || "CURRENT".equals(status)) {

                    currentVersions
                            .computeIfAbsent(
                                    sourceId,
                                    key -> new ArrayList<>()
                            )
                            .add(block);

                } else if ("PREVIOUS".equals(status)) {

                    previousVersions
                            .computeIfAbsent(
                                    sourceId,
                                    key -> new ArrayList<>()
                            )
                            .add(block);
                }

                // ARCHIVED blocks are deliberately ignored.
            }
        }

        /*
         * Step 3: Search current versions first.
         *
         * If a source has relevant current-version passages,
         * do not use its previous version.
         *
         * Otherwise, search only its immediately previous version.
         */
        Map<Path, List<String>> passagesByFile =
                new LinkedHashMap<>();

        Set<String> allSourceIds =
                new LinkedHashSet<>(currentVersions.keySet());

        allSourceIds.addAll(previousVersions.keySet());

        for (String sourceId : allSourceIds) {

            List<SourceBlockRef> currentBlocks =
                    currentVersions.getOrDefault(
                            sourceId,
                            Collections.emptyList()
                    );

            boolean currentHasEvidence = false;

            for (SourceBlockRef block : currentBlocks) {

                List<String> passages = findRelevantPassages(
                        block.content(),
                        questionTerms,
                        MAX_SELECTED_PASSAGES
                );

                if (!passages.isEmpty()) {

                    currentHasEvidence = true;

                    passagesByFile
                            .computeIfAbsent(
                                    block.file(),
                                    key -> new ArrayList<>()
                            )
                            .addAll(passages);
                }
            }

            if (!currentHasEvidence) {

                List<SourceBlockRef> previousBlocks =
                        previousVersions.getOrDefault(
                                sourceId,
                                Collections.emptyList()
                        );

                for (SourceBlockRef block : previousBlocks) {

                    List<String> passages = findRelevantPassages(
                            block.content(),
                            questionTerms,
                            MAX_SELECTED_PASSAGES
                    );

                    if (!passages.isEmpty()) {

                        passagesByFile
                                .computeIfAbsent(
                                        block.file(),
                                        key -> new ArrayList<>()
                                )
                                .addAll(passages);
                    }
                }
            }
        }

        /*
         * Step 4: Preserve existing behaviour for Markdown content
         * outside source blocks, such as document metadata.
         */
        for (Path file : candidateFiles) {

            String content = documentContents.get(file);

            Matcher matcher = SOURCE_BLOCK.matcher(content);

            String contentWithoutSourceBlocks =
                    matcher.replaceAll("");

            List<String> neutralPassages = findRelevantPassages(
                    contentWithoutSourceBlocks,
                    questionTerms,
                    MAX_SELECTED_PASSAGES
            );

            if (!neutralPassages.isEmpty()) {

                passagesByFile
                        .computeIfAbsent(
                                file,
                                key -> new ArrayList<>()
                        )
                        .addAll(neutralPassages);
            }
        }

        /*
         * Step 5: Build context while preserving the existing
         * selected-document and related-document passage limits.
         */
        StringBuilder context = new StringBuilder();

        appendFilePassages(
                context,
                selectedFile,
                passagesByFile.getOrDefault(
                        selectedFile,
                        Collections.emptyList()
                ),
                MAX_SELECTED_PASSAGES
        );

        int relatedFilesWithEvidence = 0;

        for (Path file : candidateFiles) {

            if (file.equals(selectedFile)) {
                continue;
            }

            List<String> passages = passagesByFile.getOrDefault(
                    file,
                    Collections.emptyList()
            );

            if (passages.isEmpty()) {
                continue;
            }

            if (relatedFilesWithEvidence >= MAX_RELATED_FILES) {
                break;
            }

            appendFilePassages(
                    context,
                    file,
                    passages,
                    MAX_RELATED_PASSAGES
            );

            relatedFilesWithEvidence++;
        }

        System.out.println("Version-aware context prepared.");

        return context.toString().trim();
    }

    private void appendFilePassages(
            StringBuilder context,
            Path file,
            List<String> passages,
            int maxPassages) {

        Set<String> uniquePassages = new LinkedHashSet<>(passages);

        int count = 0;

        for (String passage : uniquePassages) {

            if (count >= maxPassages) {
                break;
            }

            context.append("\n\nSOURCE: ")
                    .append(file.getFileName())
                    .append("\n")
                    .append(passage);

            count++;
        }
    }

    private List<String> findRelevantPassages(
            String markdown,
            List<String> questionTerms,
            int maxPassages) {

        List<ScoredPassage> passages = new ArrayList<>();

        Set<String> queryTerms =
                new LinkedHashSet<>(questionTerms);

        if (queryTerms.isEmpty()) {
            return Collections.emptyList();
        }

        int requiredMatches =
                queryTerms.size() <= 2 ? 1 : 2;

        for (String paragraph : markdown.split("\\R\\s*\\R")) {

            String cleaned = paragraph.trim();

            if (cleaned.isBlank()
                    || cleaned.contains(START)
                    || cleaned.contains(END)) {
                continue;
            }

            List<String> paragraphTerms =
                    TextPreprocessor.process(cleaned);

            Set<String> paragraphTermSet =
                    new HashSet<>(paragraphTerms);

            int matches = 0;

            for (String term : queryTerms) {
                if (paragraphTermSet.contains(term)) {
                    matches++;
                }
            }

            if (matches < requiredMatches) {
                continue;
            }

            double coverage =
                    (double) matches / queryTerms.size();

            double score =
                    matches * 10.0 + coverage * 100.0;

            if (cleaned.length() > MAX_PASSAGE_CHARS) {
                cleaned = cleaned.substring(
                        0,
                        MAX_PASSAGE_CHARS
                );
            }

            passages.add(
                    new ScoredPassage(cleaned, score)
            );
        }

        passages.sort(
                Comparator.comparingDouble(
                        ScoredPassage::score
                ).reversed()
        );

        List<String> result = new ArrayList<>();

        for (int i = 0;
             i < Math.min(maxPassages, passages.size());
             i++) {

            result.add(passages.get(i).content());
        }

        return result;
    }

    private List<String> extractGeneratedLinks(String markdown) {

        int start = markdown.indexOf(START);
        int end = markdown.indexOf(END);

        if (start < 0 || end < start) {
            return Collections.emptyList();
        }

        String generatedSection = markdown.substring(
                start + START.length(),
                end
        );

        Matcher matcher = MARKDOWN_LINK.matcher(generatedSection);

        Set<String> names = new LinkedHashSet<>();

        while (matcher.find()) {

            String name = matcher.group(1).trim();

            if (name.toLowerCase(Locale.ROOT).endsWith(".md")
                    && !name.contains("/")
                    && !name.contains("\\")
                    && !name.contains("..")
                    && !name.contains(":")) {

                names.add(name);
            }
        }

        return new ArrayList<>(names);
    }

    private Path resolveMarkdown(String name) throws IOException {

        if (name == null
                || name.isBlank()
                || !name.toLowerCase(Locale.ROOT).endsWith(".md")
                || name.contains("/")
                || name.contains("\\")
                || name.contains("..")) {

            throw new IllegalArgumentException(
                    "Invalid Markdown filename."
            );
        }

        Path file = KNOWLEDGE_DIR.resolve(name).normalize();

        if (!file.startsWith(KNOWLEDGE_DIR)
                || !Files.isRegularFile(file)) {

            throw new IOException(
                    "Markdown document not found: " + name
            );
        }

        return file;
    }

    private record SourceBlockRef(
            Path file,
            String sourceId,
            String versionId,
            String content) {
    }

    private record ScoredPassage(
            String content,
            double score) {
    }
}
