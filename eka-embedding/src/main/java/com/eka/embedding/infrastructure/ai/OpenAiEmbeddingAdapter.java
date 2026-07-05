package com.eka.embedding.infrastructure.ai;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;

@Component
@ConditionalOnBean(name = "openAiEmbeddingModel")
public class OpenAiEmbeddingAdapter {

    private final EmbeddingModel embeddingModel;

    public OpenAiEmbeddingAdapter(@Qualifier("openAiEmbeddingModel") EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public Mono<float[]> embed(String text) {
        // ponytail: Spring AI EmbeddingModel is blocking — wrapped in Mono.fromCallable for the reactive port
        return Mono.fromCallable(() -> embeddingModel.embed(text));
    }

    public Mono<List<float[]>> embedAll(List<String> texts) {
        return Mono.fromCallable(() -> embeddingModel.embed(texts));
    }
}
