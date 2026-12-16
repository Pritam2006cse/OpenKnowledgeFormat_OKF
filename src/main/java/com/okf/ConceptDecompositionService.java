package com.okf;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

@Service
public class ConceptDecompositionService {

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    private static final String OLLAMA_URL =
            "http://127.0.0.1:11434/api/generate";

    private static final String MODEL =
            "llama3.2:3b";

    public ConceptDecompositionService() {
        this.httpClient = HttpClient.newHttpClient();
        this.objectMapper = new ObjectMapper();
    }

    public List<ConceptNote> decompose(
            String rawMarkdown) throws Exception {

        if (rawMarkdown == null || rawMarkdown.isBlank()) {
            throw new IllegalArgumentException(
                    "Raw Markdown is empty."
            );
        }

        String prompt = buildPrompt(rawMarkdown);

        String requestBody = objectMapper.writeValueAsString(
                new OllamaRequest(MODEL, prompt, false)
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OLLAMA_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        if (response.statusCode() != 200) {
            throw new IOException(
                    "Ollama request failed. HTTP status: "
                            + response.statusCode()
            );
        }

        OllamaResponse ollamaResponse = objectMapper.readValue(
                response.body(),
                OllamaResponse.class
        );

        System.out.println("\n========== RAW OLLAMA RESPONSE ==========");
        System.out.println(ollamaResponse.response());
        System.out.println("========== END RAW RESPONSE ==========\n");

        return parseConcepts(ollamaResponse.response());
    }

    private String buildPrompt(String rawMarkdown) {

        return """
                You are the concept organization engine
                of an Open Knowledge Framework called OKF.

                Your task is to organize the supplied source
                Markdown into separate knowledge concepts.

                STRICT CONTENT PRESERVATION RULES:

                1. The source document is the only source of truth.

                2. Preserve the original factual information.
                   Do not summarize, shorten, or omit facts.

                3. Preserve technical terms, data type names,
                   definitions, numbers, ranges, examples,
                   measurements, and explanations.

                4. You may reorganize the source into sections,
                   but do not change the meaning.

                5. Do not replace actual content with placeholders
                   such as "...", "etc.", or "content here".

                6. Do not invent facts or add outside knowledge.

                7. Do not create unnecessary tiny concepts.

                8. If the source is one coherent topic,
                   return exactly one concept.

                9. Every concept must contain meaningful
                   Markdown content copied or faithfully
                   reorganized from the source.

                10. Use lowercase letters, numbers and
                    underscores for resource IDs.

                11. Return ONLY valid JSON.
                    Do not include Markdown fences.

                REQUIRED JSON STRUCTURE:

                {
                  "concepts": [
                    {
                      "resource": "example_topic",
                      "title": "Example Topic",
                      "description": "Description of the source content.",
                      "tags": ["example", "topic"],
                      "content": "# Example Topic\\n\\nActual source information."
                    }
                  ]
                }

                Do not use the example text as the actual answer.

                SOURCE DOCUMENT:

                """ + rawMarkdown;
    }

    private List<ConceptNote> parseConcepts(
            String generatedText) throws IOException {

        if (generatedText == null || generatedText.isBlank()) {
            throw new IOException(
                    "Ollama returned an empty response."
            );
        }

        int firstBrace = generatedText.indexOf('{');
        int lastBrace = generatedText.lastIndexOf('}');

        if (firstBrace == -1 || lastBrace <= firstBrace) {
            throw new IOException(
                    "Ollama response did not contain a JSON object."
            );
        }

        String cleaned = generatedText.substring(
                firstBrace,
                lastBrace + 1
        );

        ConceptResponse result = objectMapper.readValue(
                cleaned,
                ConceptResponse.class
        );

        if (result.concepts() == null
                || result.concepts().isEmpty()) {
            throw new IOException(
                    "Ollama returned no concepts."
            );
        }

        List<ConceptNote> validConcepts = new ArrayList<>();

        for (ConceptNote concept : result.concepts()) {

            if (concept == null) {
                continue;
            }

            if (isBlank(concept.resource())
                    || isBlank(concept.title())) {
                throw new IOException(
                        "A concept is missing its resource or title."
                );
            }

            if (isBlank(concept.content())) {
                System.out.println(
                        "Skipping concept without content: "
                                + concept.title()
                );
                continue;
            }

            String content = concept.content().trim();

            if (content.equals("...")
                    || content.equals("…")
                    || content.matches(
                            "(?is)^#{1,6}\\s+.*\\n+\\s*(\\.\\.\\.|…)$"
                    )) {
                throw new IOException(
                        "Concept contains placeholder content: "
                                + concept.title()
                );
            }

            if (content.length() < 40) {
                throw new IOException(
                        "Concept content is suspiciously short: "
                                + concept.title()
                );
            }

            validConcepts.add(concept);
        }

        if (validConcepts.isEmpty()) {
            throw new IOException(
                    "Ollama returned no concepts with valid content."
            );
        }

        return validConcepts;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    public record ConceptNote(
            String resource,
            String title,
            String description,
            List<String> tags,
            String content
    ) {
    }

    private record ConceptResponse(
            List<ConceptNote> concepts
    ) {
    }

    private record OllamaRequest(
            String model,
            String prompt,
            boolean stream
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record OllamaResponse(String response) {
    }
}