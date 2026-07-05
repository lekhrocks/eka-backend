package com.eka.chat.application.service;

import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class QueryRewriter {

    private final LlmPort llmPort;

    public Mono<String> rewrite(String originalQuery) {
        // HyDE: generate hypothetical answer
        String hydeSystem = "Generate a concise hypothetical answer to this question "
                + "from a developer knowledge base. Be factual and specific.";
        // Step-back: generate broader question
        String stepbackSystem = "Given this specific question, generate a broader "
                + "step-back question for better knowledge retrieval.";

        // Run both LLM calls in parallel, then combine: step-back + original + HyDE answer
        return Mono.zip(call(hydeSystem, originalQuery), call(stepbackSystem, originalQuery))
                .map(t -> t.getT2() + " " + originalQuery + " " + t.getT1())
                .onErrorResume(e -> Mono.just(originalQuery));
    }

    private Mono<String> call(String system, String user) {
        return llmPort.stream(system, user)
                .collectList()
                .map(tokens -> String.join("", tokens));
    }
}
