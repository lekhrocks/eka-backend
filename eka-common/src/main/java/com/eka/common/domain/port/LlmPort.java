package com.eka.common.domain.port;

import reactor.core.publisher.Flux;

public interface LlmPort {
    Flux<String> stream(String systemPrompt, String userMessage);

    default Flux<String> stream(String systemPrompt, String userMessage, String provider) {
        return stream(systemPrompt, userMessage);
    }
}
