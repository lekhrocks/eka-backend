package com.eka.common.domain.port;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;

public interface EmbeddingPort {
    Mono<float[]> embed(String text);

    /** Batch embed — default impl calls embed() per item. Override for provider batch APIs. */
    default Mono<List<float[]>> embedAll(List<String> texts) {
        return Flux.fromIterable(texts)
                .flatMap(this::embed)
                .collectList();
    }
}
