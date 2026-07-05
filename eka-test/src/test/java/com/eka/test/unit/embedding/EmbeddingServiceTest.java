package com.eka.test.unit.embedding;

import com.eka.embedding.application.service.EmbeddingService;
import com.eka.embedding.infrastructure.ai.OpenAiEmbeddingAdapter;
import com.eka.embedding.infrastructure.cache.EmbeddingCacheAdapter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmbeddingServiceTest {

    @Mock EmbeddingCacheAdapter cache;
    @Mock OpenAiEmbeddingAdapter openAi;

    @Test void returnsCachedEmbedding() {
        when(cache.get(anyString())).thenReturn(Mono.just(new float[]{0.1f, 0.2f}));
        var svc = new EmbeddingService(cache, "openai");
        svc.setOpenAiAdapter(openAi);
        var result = svc.embed("test").block();
        assertArrayEquals(new float[]{0.1f, 0.2f}, result);
        verify(openAi, never()).embed(anyString());
    }

    @Test void callsApiOnCacheMiss() {
        when(cache.get(anyString())).thenReturn(Mono.empty());
        when(openAi.embed(anyString())).thenReturn(Mono.just(new float[]{0.3f, 0.4f}));
        when(cache.set(anyString(), any())).thenReturn(Mono.empty().then());
        var svc = new EmbeddingService(cache, "openai");
        svc.setOpenAiAdapter(openAi);
        assertEquals(0.3f, svc.embed("new text").block()[0]);
        verify(openAi).embed("new text");
    }

    @Test void cachesAfterApiCall() {
        float[] vec = {0.5f, 0.6f};
        when(cache.get(anyString())).thenReturn(Mono.empty());
        when(openAi.embed(anyString())).thenReturn(Mono.just(vec));
        when(cache.set(anyString(), any())).thenReturn(Mono.empty().then());
        var svc = new EmbeddingService(cache, "openai");
        svc.setOpenAiAdapter(openAi);
        svc.embed("cache me").block();
        verify(cache).set(anyString(), eq(vec));
    }
}
