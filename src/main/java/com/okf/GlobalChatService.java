
package com.okf;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class GlobalChatService {

    private static final double MINIMUM_RELEVANCE_SCORE = 0.35;

    private final SearchService searchService;
    private final OllamaChatService ollamaChatService;

    public GlobalChatService(
            SearchService searchService,
            OllamaChatService ollamaChatService) {

        this.searchService = searchService;
        this.ollamaChatService = ollamaChatService;
    }

    public GlobalChatResponseDTO chat(GlobalChatRequestDTO request) throws Exception {
        // Validate the incoming request.
        if (request == null
                || request.getMessage() == null
                || request.getMessage().trim().isEmpty()) {

            return new GlobalChatResponseDTO(
                    "Please enter a question.",
                    "NO_EVIDENCE",
                    null,
                    null
            );
        }

        String question = request.getMessage().trim();

        // Search across the complete OKF knowledge library.
        List<SearchResult> results =
                searchService.semanticSearch(question);

        // No documents were found.
        if (results == null || results.isEmpty()) {

            return new GlobalChatResponseDTO(
                    "I couldn't find a relevant Markdown document in your OKF library to answer this question.",
                    "NO_EVIDENCE",
                    null,
                    null
            );
        }

        // Select the highest-ranked search result.
        SearchResult bestResult = results.get(0);

        if (bestResult == null || bestResult.getDocument() == null) {

            return new GlobalChatResponseDTO(
                    "I couldn't find a valid Markdown document to answer this question.",
                    "NO_EVIDENCE",
                    null,
                    null
            );
        }

        // Check whether the selected document is sufficiently relevant.
        double relevanceScore = bestResult.getSemanticScore();

        if (relevanceScore < MINIMUM_RELEVANCE_SCORE) {

            return new GlobalChatResponseDTO(
                    "I couldn't find a sufficiently relevant Markdown document in your OKF library to answer this question.",
                    "NO_EVIDENCE",
                    null,
                    null
            );
        }

        // Get the selected Markdown document.
        Document document = bestResult.getDocument();

        String markdown = bestResult.getContent();

        if (markdown == null || markdown.trim().isEmpty()) {
            markdown = document.getContent();
        }

        String markdownName = document.getTitle();
        String sourceTitle = document.getTitle();

        if (markdown == null || markdown.trim().isEmpty()) {

            return new GlobalChatResponseDTO(
                    "The selected Markdown document does not contain readable content.",
                    "NO_EVIDENCE",
                    markdownName,
                    sourceTitle
            );
        }

        // Generate an answer using only the selected Markdown document.
        String answer = ollamaChatService.generateGlobalAnswer(
                markdown,
                markdownName,
                question,
                request.getHistory()
        );

        // Handle answers where the selected document has no evidence.
        if (answer == null || answer.trim().isEmpty()) {

            return new GlobalChatResponseDTO(
                    "I couldn't find the answer in the selected Markdown document.",
                    "NO_EVIDENCE",
                    markdownName,
                    sourceTitle
            );
        }

        if (answer.startsWith("[NO_EVIDENCE]")) {

            String cleanAnswer = answer
                    .replace("[NO_EVIDENCE]", "")
                    .trim();

            if (cleanAnswer.isEmpty()) {
                cleanAnswer = "The selected Markdown document does not contain enough information to answer this question.";
            }

            return new GlobalChatResponseDTO(
                    cleanAnswer,
                    "NO_EVIDENCE",
                    markdownName,
                    sourceTitle
            );
        }

        // Return the answer with its source document.
        return new GlobalChatResponseDTO(
                answer,
                "ANSWER",
                markdownName,
                sourceTitle
        );
    }
}
