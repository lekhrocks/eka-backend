package com.eka.embedding.infrastructure.cache;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
@RequiredArgsConstructor
public class EmbeddingCacheAdapter {

    private static final String KEY_PREFIX = "embedding:";
    private static final Duration TTL = Duration.ofDays(7);

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    public Mono<float[]> get(String sha256Hex) {
        return redisTemplate.opsForValue().get(KEY_PREFIX + sha256Hex)
                .map(this::deserialize);
    }

    public Mono<Void> set(String sha256Hex, float[] vector) {
        return redisTemplate.opsForValue()
                .set(KEY_PREFIX + sha256Hex, serialize(vector), TTL)
                .then();
    }

    private String serialize(float[] vector) {
        try {
            return objectMapper.writeValueAsString(vector);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to serialize embedding", e);
        }
    }

    private float[] deserialize(String json) {
        try {
            return objectMapper.readValue(json, float[].class);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Failed to deserialize embedding", e);
        }
    }
}
