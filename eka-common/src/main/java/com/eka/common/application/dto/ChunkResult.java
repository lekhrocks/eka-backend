package com.eka.common.application.dto;

import java.util.Map;
import java.util.UUID;

public record ChunkResult(
    UUID chunkId,
    String content,
    double score,
    Map<String, String> metadata
) {}
