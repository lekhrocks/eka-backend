package com.eka.common.application.dto;

import java.util.List;
import java.util.UUID;

public record ChatResponse(
    String answer,
    List<Citation> citations,
    UUID conversationId
) {}
