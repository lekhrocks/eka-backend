package com.eka.test.unit.ingestion;

import com.eka.embedding.application.service.EmbeddingService;
import com.eka.embedding.infrastructure.ai.OpenAiEmbeddingAdapter;
import com.eka.embedding.infrastructure.ai.VoyageEmbeddingAdapter;
import com.eka.embedding.infrastructure.cache.EmbeddingCacheAdapter;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmbeddingServiceVoyageTest {

    @Test void voyageProviderUsesVoyageAdapter() {
        var cache = mock(EmbeddingCacheAdapter.class);
        var openAi = mock(OpenAiEmbeddingAdapter.class);
        var voyage = mock(VoyageEmbeddingAdapter.class);
        when(cache.get(anyString())).thenReturn(Mono.empty());
        when(voyage.embed(anyString())).thenReturn(Mono.just(new float[]{0.7f, 0.8f}));
        when(cache.set(anyString(), any())).thenReturn(Mono.empty().then());
        var svc = new EmbeddingService(cache, "voyage");
        svc.setOpenAiAdapter(openAi);
        svc.setVoyageAdapter(voyage);
        assertEquals(0.7f, svc.embed("test").block()[0]);
        verify(openAi, never()).embed(anyString());
    }

    @Test void openaiProviderByDefault() {
        var cache = mock(EmbeddingCacheAdapter.class);
        var openAi = mock(OpenAiEmbeddingAdapter.class);
        when(cache.get(anyString())).thenReturn(Mono.empty());
        when(openAi.embed(anyString())).thenReturn(Mono.just(new float[]{0.1f, 0.2f}));
        when(cache.set(anyString(), any())).thenReturn(Mono.empty().then());
        var svc = new EmbeddingService(cache, "openai");
        svc.setOpenAiAdapter(openAi);
        assertEquals(0.1f, svc.embed("test").block()[0]);
        verify(openAi).embed("test");
    }
}
