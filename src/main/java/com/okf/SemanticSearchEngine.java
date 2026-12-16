
package com.okf;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SemanticSearchEngine {

    private final OllamaEmbeddingService embeddingService;
    private final SemanticIndex semanticIndex;
    private final MarkdownContentLoader contentLoader;

    private final java.util.function.DoubleSupplier keywordBoost;

    public SemanticSearchEngine(
            SemanticIndex semanticIndex,
            java.util.function.DoubleSupplier keywordBoost) {

        this.keywordBoost = keywordBoost;

        this.embeddingService =
                new OllamaEmbeddingService();

        this.semanticIndex =
                semanticIndex;

        this.contentLoader =
                new MarkdownContentLoader();
    }

    public List<SearchResult> search(String query)
            throws Exception {

        List<Double> queryEmbedding =
                embeddingService.getQueryEmbedding(query);

        if (queryEmbedding.isEmpty()) {
            return new ArrayList<>();
        }

        // 1. Semantic search.
        List<SearchResult> results = new ArrayList<>();

        for (DocumentEmbedding documentEmbedding :
                semanticIndex.getDocumentEmbeddings()) {

            double similarity = cosineSimilarity(
                    queryEmbedding,
                    documentEmbedding.getEmbedding()
            );

            results.add(
                    new SearchResult(
                            documentEmbedding.getDocument(),
                            similarity
                    )
            );
        }

        // 2. FTS5 keyword search, one meaningful word at a time, so that
        // rare words count for more than words found in many documents.
        List<String> terms = QueryTerms.of(query);
        Map<String, Set<String>> matches = new LinkedHashMap<>();
        Map<String, Double> weights = new LinkedHashMap<>();
        double totalWeight = 0.0;

        for (String term : terms) {
            Set<String> ids = new HashSet<>(semanticIndex.searchKeyword(term));
            double weight = Math.log(1.0 + (double) results.size() / (1.0 + ids.size()));
            matches.put(term, ids);
            weights.put(term, weight);
            totalWeight += weight;
        }

        System.out.println("\n========== HYBRID SEARCH ==========");
        System.out.println("Query: " + query + " | Key words: " + terms);

        // 3. Combine semantic and keyword results.
        List<SearchResult> combinedResults = new ArrayList<>();

        for (SearchResult result : results) {

            Document document = result.getDocument();
            double matched = 0.0;

            for (String term : terms) {
                if (matches.get(term).contains(document.getId())) {
                    matched += weights.get(term);
                }
            }

            double coverage = totalWeight == 0.0 ? 0.0 : matched / totalWeight;

            String content;
            try {
                content = contentLoader.load(document.getId());
            } catch (java.io.IOException e) {
                // Deleted since the last index reload: leave it out.
                System.out.println("Skipping missing file: " + document.getId());
                continue;
            }

            SearchResult combined = new SearchResult(
                    document,
                    result.getSemanticScore(),
                    result.getSemanticScore() + keywordBoost.getAsDouble() * coverage,
                    content
            );

            List<String> titleTerms = QueryTerms.of(document.getTitle());
            combined.setKeywordEvidence(
                    coverage,
                    !titleTerms.isEmpty() && terms.containsAll(titleTerms)
            );
            combinedResults.add(combined);
        }

        // 4. Sort by final hybrid score.
        combinedResults.sort(
                Comparator.comparingDouble(
                        SearchResult::getScore
                ).reversed()
        );

        // 5. Display both scores for analysis.
        System.out.println("\nHybrid results:");

        combinedResults.stream().limit(5).forEach(result ->
                System.out.println(String.format(
                        "%s | semantic %.4f | keywords %.2f | final %.4f",
                        result.getDocument().getId(),
                        result.getSemanticScore(),
                        result.getKeywordScore(),
                        result.getScore())));

        System.out.println("=================================\n");

        return combinedResults;
    }

    private double cosineSimilarity(
            List<Double> vectorA,
            List<Double> vectorB) {

        if (vectorA.size() != vectorB.size()) {

            throw new IllegalArgumentException(
                    "Vectors must have the same dimensions."
            );
        }

        double dotProduct = 0.0;
        double magnitudeA = 0.0;
        double magnitudeB = 0.0;

        for (int i = 0; i < vectorA.size(); i++) {

            double a = vectorA.get(i);
            double b = vectorB.get(i);

            dotProduct += a * b;
            magnitudeA += a * a;
            magnitudeB += b * b;
        }

        if (magnitudeA == 0.0 || magnitudeB == 0.0) {
            return 0.0;
        }

        return dotProduct /
                (Math.sqrt(magnitudeA) * Math.sqrt(magnitudeB));
    }
}
