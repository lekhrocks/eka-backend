package com.eka.common.application.dto;

import java.time.Instant;
import java.util.UUID;

public record IngestionStatusEvent(
    UUID sourceId,
    UUID documentId,
    String status,
    int totalChunks,
    int processedChunks,
    String errorMessage,
    Instant timestamp
) {
    public IngestionStatusEvent(UUID sourceId, UUID documentId, String status,
                                 int totalChunks, int processedChunks, String errorMessage) {
        this(sourceId, documentId, status, totalChunks, processedChunks, errorMessage, Instant.now());
    }
}
