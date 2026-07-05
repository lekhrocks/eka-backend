package com.eka.test.unit.chat;

import com.eka.chat.infrastructure.cache.SearchCacheService;
import com.eka.common.domain.port.EmbeddingPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SearchCacheServiceTest {

    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    private final ValueOperations<String, String> ops = mock(ValueOperations.class);
    private final ObjectMapper mapper = new ObjectMapper();
    private final EmbeddingPort mockEmbedding = mock(EmbeddingPort.class);
    private final SearchCacheService cache = new SearchCacheService(redis, mapper, mockEmbedding);

    @Test
    void cacheMissReturnsEmpty() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenReturn(null);
        assertTrue(cache.get("query", "hybrid", 10, String.class).isEmpty());
    }

    @Test
    void cacheHitReturnsValue() {
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get(anyString())).thenReturn("\"cached-result\"");
        assertTrue(cache.get("query", "hybrid", 10, String.class).isPresent());
    }

    @Test
    void setStoresValue() {
        when(redis.opsForValue()).thenReturn(ops);
        cache.set("query", "semantic", 5, "result");
        verify(ops).set(anyString(), eq("\"result\""), any());
    }
}
