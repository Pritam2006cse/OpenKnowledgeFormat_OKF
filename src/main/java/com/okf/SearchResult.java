
package com.okf;

public class SearchResult {

    private Document document;
    private double score;
    private double semanticScore;
    private String content;

    // Existing constructor preserved.
    public SearchResult(
            Document document,
            double score) {

        this.document = document;
        this.score = score;
        this.semanticScore = score;
    }

    // Existing constructor preserved.
    public SearchResult(
            Document document,
            double score,
            String content) {

        this.document = document;
        this.score = score;
        this.semanticScore = score;
        this.content = content;
    }

    // New constructor for hybrid search.
    public SearchResult(
            Document document,
            double semanticScore,
            double score,
            String content) {

        this.document = document;
        this.semanticScore = semanticScore;
        this.score = score;
        this.content = content;
    }

    public Document getDocument() {
        return document;
    }

    public double getScore() {
        return score;
    }

    public double getSemanticScore() {
        return semanticScore;
    }

    public String getContent() {
        return content;
    }
}
