package com.eka.test.support;

import com.eka.common.domain.port.LlmPort;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
@Primary
public class MockLlmAdapter implements LlmPort {
    @Override
    public Flux<String> stream(String systemPrompt, String userMessage) {
        return Flux.just("mocked response");
    }

    @Override
    public Flux<String> stream(String systemPrompt, String userMessage, String provider) {
        return Flux.just("mocked response");
    }
}
