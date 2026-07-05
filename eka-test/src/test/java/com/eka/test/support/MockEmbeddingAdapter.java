package com.eka.test.support;

import com.eka.common.domain.port.EmbeddingPort;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@Primary
public class MockEmbeddingAdapter implements EmbeddingPort {
    @Override
    public Mono<float[]> embed(String text) {
        return Mono.just(new float[]{0.0f, 0.1f, 0.2f, 0.3f});
    }
}
