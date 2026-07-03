package com.eka.common.application.dto;

import java.util.List;

public record SearchResult(
    List<ChunkResult> results,
    long totalHits,
    int page
) {}
