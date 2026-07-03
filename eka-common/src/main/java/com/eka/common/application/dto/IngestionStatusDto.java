package com.eka.common.application.dto;

import java.util.UUID;

public record IngestionStatusDto(
    UUID sourceId,
    UUID documentId,
    String status,
    int totalChunks,
    int processedChunks,
    String errorMessage
) {}
