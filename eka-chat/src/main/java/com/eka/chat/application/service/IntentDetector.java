package com.eka.chat.application.service;

import com.eka.common.domain.enums.Intent;
import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.regex.Pattern;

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

    public Mono<Intent> detect(String message) {
        if (LOG_PATTERN.matcher(message).find())        return Mono.just(Intent.LOG_ANALYSIS);
        if (API_PATTERN.matcher(message).find())       return Mono.just(Intent.API_QUERY);
        if (CODE_PATTERN.matcher(message).find())      return Mono.just(Intent.CODE_QUERY);
        if (ARCHITECTURE_PATTERN.matcher(message).find()) return Mono.just(Intent.ARCHITECTURE_QUERY);
        if (DOC_PATTERN.matcher(message).find())       return Mono.just(Intent.DOCUMENT_QA);
        return detectWithLlm(message);
    }

    // ponytail: LLM classification is async-flow composed up the call chain (no .block())
    private Mono<Intent> detectWithLlm(String message) {
        String system = "Classify the following software engineering query into exactly one: " +
                "CODE_QUERY, API_QUERY, ARCHITECTURE_QUERY, LOG_ANALYSIS, DOCUMENT_QA, GENERAL. " +
                "Reply with only the intent name.";
        return llmPort.stream(system, message)
                .collectList()
                .map(tokens -> Intent.valueOf(String.join("", tokens).trim().toUpperCase()))
                .onErrorResume(e -> {
                    // LLM failure → downgrade to GENERAL; regex path already tried above
                    return Mono.just(Intent.GENERAL);
                });
    }
}
