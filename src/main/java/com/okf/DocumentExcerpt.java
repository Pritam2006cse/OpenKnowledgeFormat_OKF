package com.okf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Prepares one Markdown document for the chat model: removes metadata and
 * generated links and, for long documents, keeps the parts that best match
 * the question so the prompt fits in the model's context window.
 */
final class DocumentExcerpt {

    private DocumentExcerpt() {
    }

    static String of(String markdown, String question, int limit) {
        if (markdown == null) {
            return "";
        }

        String text = markdown
                .replace("\r\n", "\n")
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
