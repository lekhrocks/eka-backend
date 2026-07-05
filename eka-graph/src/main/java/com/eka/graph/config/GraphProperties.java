package com.eka.graph.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "eka.graph")
public class GraphProperties {

    /** Enable knowledge graph integration (requires Neo4j). */
    private boolean enabled = false;

    /** Extraction mode: regex (default) or both (regex + LLM fallback). */
    private String extractionMode = "regex";

    /** Score multiplier for results with related graph entities (1.0 = no boost). */
    private double scoreBoost = 1.1;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getExtractionMode() { return extractionMode; }
    public void setExtractionMode(String extractionMode) { this.extractionMode = extractionMode; }
    public double getScoreBoost() { return scoreBoost; }
    public void setScoreBoost(double scoreBoost) { this.scoreBoost = scoreBoost; }
}
