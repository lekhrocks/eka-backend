package com.eka.chat.application.service;

import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class QueryRewriter {

    private final LlmPort llmPort;

    public String rewrite(String originalQuery) {
        // HyDE: generate hypothetical answer
        String hydeSystem = "Generate a concise hypothetical answer to this question "
                + "from a developer knowledge base. Be factual and specific.";
        String hydeAnswer = call(hydeSystem, originalQuery);

        // Step-back: generate broader question
        String stepbackSystem = "Given this specific question, generate a broader "
                + "step-back question for better knowledge retrieval.";
        String stepbackQuery = call(stepbackSystem, originalQuery);

        // Combine: step-back + original + hypothetical answer
        return stepbackQuery + " " + originalQuery + " " + hydeAnswer;
    }

    private String call(String system, String user) {
        return llmPort.stream(system, user)
                .collectList().block().stream()
                .collect(Collectors.joining());
    }
}
