package com.eka.test.unit.embedding;

import com.eka.embedding.infrastructure.cache.EmbeddingCacheAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.data.redis.core.ReactiveValueOperations;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EmbeddingCacheAdapterTest {

    private final ReactiveRedisTemplate<String, String> redis = mock(ReactiveRedisTemplate.class);
    private final ReactiveValueOperations<String, String> ops = mock(ReactiveValueOperations.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final EmbeddingCacheAdapter cache = new EmbeddingCacheAdapter(redis, mapper);

    @Test void cacheHitReturnsVector() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get("embedding:abc")).thenReturn(Mono.just("[0.1,0.2,0.3]"));
        StepVerifier.create(cache.get("abc"))
                .expectNextMatches(v -> v.length == 3 && v[0] == 0.1f)
                .verifyComplete();
    }

    @Test void cacheMissReturnsEmpty() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get("embedding:abc")).thenReturn(Mono.empty());
        StepVerifier.create(cache.get("abc")).verifyComplete();
    }

    @Test void setStoresSerializedVector() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.set(anyString(), anyString(), any())).thenReturn(Mono.just(true));
        StepVerifier.create(cache.set("abc", new float[]{0.1f, 0.2f})).verifyComplete();
    }
}
