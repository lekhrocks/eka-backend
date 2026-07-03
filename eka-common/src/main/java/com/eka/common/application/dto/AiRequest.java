package com.eka.common.application.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.Map;

public record AiRequest(
    @NotBlank String prompt,
    Map<String, String> context
) {}
