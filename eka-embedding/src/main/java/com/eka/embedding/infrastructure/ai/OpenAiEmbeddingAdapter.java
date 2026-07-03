package com.eka.embedding.infrastructure.ai;

import com.eka.common.domain.port.EmbeddingPort;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnMissingBean(EmbeddingPort.class)
@ConditionalOnBean(name = "openAiEmbeddingModel")
public class OpenAiEmbeddingAdapter {

    private final EmbeddingModel embeddingModel;

    public OpenAiEmbeddingAdapter(@Qualifier("openAiEmbeddingModel") EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public float[] embed(String text) {
        return embeddingModel.embed(text);
    }
}
