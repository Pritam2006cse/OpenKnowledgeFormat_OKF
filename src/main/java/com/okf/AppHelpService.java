package com.okf;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Recognises questions about the OKF application and answers them from
 * okf-help.md. Patterns must match the whole question, so that a library
 * question such as "how do I convert HTML to Markdown in Python" is not
 * mistaken for application help.
 */
@Service
public class AppHelpService {

    private static final String APP = "(okf|open knowledge format|this (app|application|website|site|tool))";
    private static final String HOW = "(how (do|can|should) (i|we)|how to)";
    private static final String MINE = "((a|an|the|my|new|uploaded|converted) )*";
    private static final String DOCS = "(pdfs?|documents?|files?)";
    private static final String IN_APP = "( (to|into|in|on) (" + APP + "|" + MINE + "(knowledge )?library))?";

    private static final Map<String, List<Pattern>> TOPICS = new LinkedHashMap<>();

    private static void topic(String id, String... patterns) {
        TOPICS.put(id, java.util.Arrays.stream(patterns).map(Pattern::compile).toList());
    }

    static {
        topic("overview",
                "(what is|whats|explain) " + APP,
                "(how does|explain how) " + APP + " works?",
                "what (does|can) (" + APP + "|you) do",
                HOW + " use " + APP,
                "(help|help me|help me use " + APP + ")");
        topic("upload",
                "(" + HOW + "|where (do|can) i) (upload|add|import) " + MINE + DOCS + IN_APP,
                "(what|which) (file )?(types|formats|files) (can i upload|are supported|does " + APP + " (support|accept))");
        topic("conversion",
                "(is|does) (it|" + APP + ") (converting|convert)( " + MINE + DOCS + ")?( (in)?to)? markdown",
                "how (is|are) " + MINE + DOCS + " converted( (in)?to markdown)?",
                "how does " + MINE + "(" + DOCS + " )?(to )?markdown conversion work",
                "how does (" + APP + "|it) convert " + MINE + DOCS + "( (in)?to markdown)?",
                HOW + " convert " + MINE + DOCS + " (in)?to markdown" + IN_APP);
        topic("where",
                "where (can|do) i (find|see|view|open) " + MINE + "(markdown( " + DOCS + ")?|" + DOCS + "|knowledge)",
                "where (is|are) " + MINE + "(markdown( " + DOCS + ")?|converted " + DOCS + ")( (stored|saved|kept))?");
        topic("search",
                HOW + " search( (for )?" + MINE + "(knowledge( library)?|library|" + DOCS + "))?" + IN_APP,
                "how does (the )?search( page| section)?( in " + APP + ")? work");
        topic("knowledge",
                "(" + HOW + " use|what is|what does|how does) (the )?knowledge (section|page|tab)( do| work| for)?");
        topic("semantic-vs-keyword",
                "(what is|whats|explain) the difference between (semantic( search)? and keyword|keyword( search)? and semantic) search");
        topic("manage",
                HOW + " (delete|remove|edit|rename|update) " + MINE + DOCS + IN_APP);
        topic("assistant",
                "how does (the|this) (assistant|chatbot|chat) work",
                "who are you");
    }

    private final Map<String, String> sections = new LinkedHashMap<>();

    public AppHelpService() throws IOException {
        String text = new ClassPathResource("okf-help.md")
                .getContentAsString(StandardCharsets.UTF_8)
                .replaceAll("(?s)<!--.*?-->", "");
        for (String block : text.split("(?m)^## ")) {
            int newline = block.indexOf('\n');
            if (newline > 0) {
                sections.put(block.substring(0, newline).trim(), block.substring(newline + 1).trim());
            }
        }
    }

    public Optional<String> answer(String question) {
        String normalized = normalize(question);
        return TOPICS.entrySet().stream()
                .filter(entry -> entry.getValue().stream().anyMatch(p -> p.matcher(normalized).matches()))
                .map(entry -> sections.get(entry.getKey()))
                .findFirst();
    }

    static String normalize(String question) {
        return question.toLowerCase(Locale.ROOT)
                .replaceAll("['’]", "")
                .replaceAll("[^\\p{L}\\p{N}]+", " ")
                .trim()
                .replaceAll("^((hi|hey|hello|please|so|and|can you|could you|tell me|explain to me) )+", "")
                .replaceAll("( please)$", "");
    }
}
