package com.eka.chat.application.service;

import com.eka.common.domain.enums.Intent;
import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class IntentDetector {

    private final LlmPort llmPort;

    private static final Pattern CODE_PATTERN = Pattern.compile(
            "\\b(function|class|method|variable|code|implement|refactor|debug|compile)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern API_PATTERN = Pattern.compile(
            "\\b(api|endpoint|swagger|openapi|rest|graphql|post\\b|get\\b|put\\b|delete\\b|schema)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern ARCHITECTURE_PATTERN = Pattern.compile(
            "\\b(architecture|flow|diagram|design|pattern|component|service|how does|system)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern LOG_PATTERN = Pattern.compile(
            "\\b(error|exception|stack.?trace|log|crash|fail|NPE|nullpointer|timeout|oom)\\b",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DOC_PATTERN = Pattern.compile(
            "\\b(document|manual|guide|readme|explain|what is|summary|describe)\\b",
            Pattern.CASE_INSENSITIVE);

    public Intent detect(String message) {
        if (LOG_PATTERN.matcher(message).find()) return Intent.LOG_ANALYSIS;
        if (API_PATTERN.matcher(message).find()) return Intent.API_QUERY;
        if (CODE_PATTERN.matcher(message).find()) return Intent.CODE_QUERY;
        if (ARCHITECTURE_PATTERN.matcher(message).find()) return Intent.ARCHITECTURE_QUERY;
        if (DOC_PATTERN.matcher(message).find()) return Intent.DOCUMENT_QA;
        return detectWithLlm(message);
    }

    // ponytail: synchronous block() for a 1-shot ~200ms classification call
    private Intent detectWithLlm(String message) {
        String system = "Classify the following software engineering query into exactly one: " +
                "CODE_QUERY, API_QUERY, ARCHITECTURE_QUERY, LOG_ANALYSIS, DOCUMENT_QA, GENERAL. " +
                "Reply with only the intent name.";
        try {
            String result = llmPort.stream(system, message)
                    .collectList().block().stream().collect(Collectors.joining());
            return Intent.valueOf(result.trim().toUpperCase());
        } catch (Exception e) {
            return Intent.GENERAL;
        }
    }
}
