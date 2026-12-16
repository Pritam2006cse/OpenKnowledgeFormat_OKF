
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

    // Set by hybrid search: how well the question's key words match this document.
    private double keywordScore;
    private boolean titleMatch;

    void setKeywordEvidence(double keywordScore, boolean titleMatch) {
        this.keywordScore = keywordScore;
        this.titleMatch = titleMatch;
    }

    public double getKeywordScore() {
        return keywordScore;
    }

    public boolean isTitleMatch() {
        return titleMatch;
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
