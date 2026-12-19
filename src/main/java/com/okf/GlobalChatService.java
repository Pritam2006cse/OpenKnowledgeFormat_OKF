package com.okf;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class GlobalChatService {

    private static final String NOT_FOUND =
            "I couldn't find a sufficiently relevant Markdown document in your OKF library to answer this question.";

    private static final Pattern LIBRARY_OVERVIEW = Pattern.compile(
            "(what are|list|show( me)?) (all )?(the )?(main )?(topics|documents|files)( are)? (in|of) (my|the) (knowledge )?library"
                    + "|what (topics|documents|files) (are in (my|the) (knowledge )?library|do i have)"
                    + "|whats in my (knowledge )?library"
                    + "|list (all )?(my )?(topics|documents)");

    private static final Pattern FOLLOW_UP = Pattern.compile(
            "(what about|how about|and) .*|.*\\b(it|its|they|them|their|that|those|these|this one)\\b.*");

    private final SearchService searchService;
    private final OllamaChatService ollamaChatService;
    private final AppHelpService appHelpService;

    @Value("${okf.assistant.min-semantic-score:0.35}")
    private double minimumSemanticScore = 0.35;

    @Value("${okf.assistant.title-match-floor:0.25}")
    private double titleMatchFloor = 0.25;

    @Value("${okf.assistant.max-document-characters:12000}")
    private int maxDocumentCharacters = 12000;

    public GlobalChatService(
            SearchService searchService,
            OllamaChatService ollamaChatService,
            AppHelpService appHelpService) {

        this.searchService = searchService;
        this.ollamaChatService = ollamaChatService;
        this.appHelpService = appHelpService;
    }

    public GlobalChatResponseDTO chat(GlobalChatRequestDTO request) throws Exception {

        String question = request.getMessage().trim();

        // Route 1: questions about the application itself.
        Optional<String> help = appHelpService.answer(question);
        if (help.isPresent()) {
            return new GlobalChatResponseDTO(
                    help.get(), "ANSWER", null, "OKF application help", "APP_HELP");
        }

        // Route 2: "what is in my library?"
        if (LIBRARY_OVERVIEW.matcher(AppHelpService.normalize(question)).matches()) {
            return libraryOverview();
        }

        // Route 3: answer from the single best supported Markdown document.
        List<SearchResult> results =
                searchService.semanticSearch(retrievalQuery(question, request.getHistory()));

        // Results are in ranking order: take the first one with enough evidence.
        SearchResult best = results.stream()
                .filter(this::isSupported)
                .findFirst()
                .orElse(null);

        if (best == null) {
            return noEvidence(NOT_FOUND, null, null);
        }

        Document document = best.getDocument();
        String filename = document.getId();
        String markdown = DocumentExcerpt.of(best.getContent(), question, maxDocumentCharacters);

        if (markdown.isBlank()) {
            return noEvidence("The selected Markdown document does not contain readable content.",
                    filename, document.getTitle());
        }

        String answer = ollamaChatService.generateGlobalAnswer(
                markdown, filename, question, request.getHistory());

        if (answer.contains("NO_EVIDENCE")) {
            String explanation = answer.replaceAll("\\[?NO_EVIDENCE\\]?[:\\-]?", "").trim();
            return noEvidence(
                    explanation.isEmpty()
                            ? "The closest document does not contain enough information to answer this question."
                            : explanation,
                    filename, document.getTitle());
        }

        return new GlobalChatResponseDTO(
                answer, "ANSWER", filename, document.getTitle(), "KNOWLEDGE");
    }

    boolean isSupported(SearchResult result) {
        if (result.getSemanticScore() >= minimumSemanticScore) {
            return true;
        }
        return result.isTitleMatch()
                && result.getKeywordScore() >= 0.99
                && result.getSemanticScore() >= titleMatchFloor;
    }

    // A follow-up such as "what about its range?" is searched together with the previous question.
    private String retrievalQuery(String question, List<ChatMessageDTO> history) {
        if (history == null || !FOLLOW_UP.matcher(AppHelpService.normalize(question)).matches()) {
            return question;
        }
        for (int i = history.size() - 1; i >= 0; i--) {
            ChatMessageDTO item = history.get(i);
            if (item != null && "user".equals(item.getRole()) && item.getContent() != null) {
                return item.getContent() + " " + question;
            }
        }
        return question;
    }

    private GlobalChatResponseDTO libraryOverview() {
        List<Document> documents = new ArrayList<>(searchService.getDocuments());

        if (documents.isEmpty()) {
            return noEvidence("Your knowledge library is empty. Upload a PDF on the Upload page to get started.",
                    null, null);
        }

        documents.sort(Comparator.comparing(Document::getTitle, String.CASE_INSENSITIVE_ORDER));

        int limit = 40;
        String list = documents.stream()
                .limit(limit)
                .map(d -> "- **" + d.getTitle() + "** (`" + d.getId() + "`)")
                .collect(Collectors.joining("\n"));

        if (documents.size() > limit) {
            list += "\n\n...and " + (documents.size() - limit) + " more. See the Knowledge page.";
        }

        return new GlobalChatResponseDTO(
                "### Your library has " + documents.size() + " documents\n" + list,
                "ANSWER", null, "Your knowledge library", "LIBRARY_OVERVIEW");
    }

    private GlobalChatResponseDTO noEvidence(String message, String filename, String title) {
        return new GlobalChatResponseDTO(message, "NO_EVIDENCE", filename, title, "KNOWLEDGE");
    }
}
