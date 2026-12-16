package com.okf;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Reduces a question to the words that carry its meaning. */
final class QueryTerms {

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "about", "all", "am", "an", "and", "any", "are", "as", "at", "be", "been",
            "between", "but", "by", "can", "could", "define", "describe", "did", "difference",
            "different", "do", "document", "does", "explain", "file", "for", "from", "give",
            "had", "has", "have", "how", "i", "in", "into", "is", "it", "its", "list", "me",
            "mean", "my", "of", "on", "or", "our", "please", "should", "show", "tell", "than",
            "that", "the", "their", "them", "there", "these", "they", "this", "those", "to",
            "uploaded", "used", "using", "was", "we", "were", "what", "when", "where", "which",
            "who", "why", "will", "with", "would", "you", "your");

    private QueryTerms() {
    }

    static List<String> of(String text) {
        Set<String> terms = new LinkedHashSet<>();
        if (text != null) {
            for (String word : text.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
                if (word.length() > 1 && !STOP_WORDS.contains(word)) {
                    terms.add(singular(word));
                }
            }
        }
        return List.copyOf(terms);
    }

    // Light plural handling so that "types" also matches "type".
    private static String singular(String word) {
        if (word.length() > 3 && word.endsWith("s")
                && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
            return word.substring(0, word.length() - 1);
        }
        return word;
    }
}
