package com.eka.common.application.dto;

import java.time.Instant;
import java.util.UUID;

public record IngestionRequestEvent(
    UUID sourceId,
    String sourceType,
    String triggeredBy,
    Instant requestedAt
) {}
