package com.okf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Prepares one Markdown document for the chat model: removes metadata and
 * generated links and, for long documents, keeps the parts that best match
 * the question so the prompt fits in the model's context window.
 */
final class DocumentExcerpt {

    private DocumentExcerpt() {
    }

    private static final Pattern SOURCE_BLOCK = Pattern.compile(
            "(?s)<!-- OKF_SOURCE_START: (\\w+)[^>]*?(?:STATUS: (\\w+))? -->(.*?)<!-- OKF_SOURCE_END: \\1 -->");

    private static final Pattern VERSION_DETAILS = Pattern.compile(
            "(?m)^(## Source Information|\\*\\*(Version|Source|Version ID|Version status|"
                    + "Publication date|Date basis):\\*\\*.*)$\\n?");

    /**
     * A file keeps earlier uploads of the same PDF. Only the newest is shown to
     * the model: CURRENT, or PREVIOUS when the latest upload no longer has the
     * topic. ARCHIVED versions are never used.
     */
    private static String latestVersions(String markdown) {
        Set<String> current = SOURCE_BLOCK.matcher(markdown).results()
                .filter(block -> "CURRENT".equals(block.group(2)))
                .map(block -> block.group(1))
                .collect(Collectors.toSet());

        return SOURCE_BLOCK.matcher(markdown).replaceAll(block -> {
            String status = block.group(2) == null ? "CURRENT" : block.group(2);
            boolean use = status.equals("CURRENT")
                    || (status.equals("PREVIOUS") && !current.contains(block.group(1)));
            return use
                    ? Matcher.quoteReplacement(
                            VERSION_DETAILS.matcher(block.group(3)).replaceAll("").trim())
                    : "";
        });
    }

    static String of(String markdown, String question, int limit) {
        if (markdown == null) {
            return "";
        }

        String text = latestVersions(markdown.replace("\r\n", "\n"))
                .replaceAll("(?s)\\A\\s*---\n.*?\n---\n", "")
                .replaceAll("(?s)<!-- OKF_AUTO_LINKS_START -->.*?<!-- OKF_AUTO_LINKS_END -->", "")
                .trim();

        if (text.length() <= limit) {
            return text;
        }

        List<String> blocks = new ArrayList<>();
        for (String block : text.split("\n\\s*\n")) {
            // Cut oversized blocks so that every piece can be chosen.
            for (int i = 0; i < block.length(); i += 1500) {
                blocks.add(block.substring(i, Math.min(block.length(), i + 1500)));
            }
        }

        List<String> terms = QueryTerms.of(question);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < blocks.size(); i++) {
            order.add(i);
        }
        // Most matching blocks first; the opening block always leads.
        order.sort(Comparator.<Integer>comparingLong(i -> i == 0 ? Long.MAX_VALUE
                : terms.stream().filter(blocks.get(i).toLowerCase()::contains).count()).reversed());

        boolean[] keep = new boolean[blocks.size()];
        int used = 0;
        for (int i : order) {
            if (used + blocks.get(i).length() <= limit) {
                keep[i] = true;
                used += blocks.get(i).length() + 2;
            }
        }

        StringBuilder excerpt = new StringBuilder();
        for (int i = 0; i < blocks.size(); i++) {
            if (keep[i]) {
                excerpt.append(blocks.get(i)).append("\n\n");
            }
        }
        return excerpt.toString().trim();
    }
}
