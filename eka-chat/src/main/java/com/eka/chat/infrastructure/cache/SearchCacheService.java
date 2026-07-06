package com.eka.chat.infrastructure.cache;

import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.util.Sha256Utils;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SearchCacheService {

    private static final String PREFIX = "search:";
    private static final Duration TTL = Duration.ofMinutes(10);
    private static final String SEMANTIC_INDEX_PREFIX = "search:semantic:idx:";
    private static final double DEFAULT_SIMILARITY_THRESHOLD = 0.95;

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final EmbeddingPort embeddingService;

    @Value("${eka.search.semantic-cache.enabled:false}")
    private boolean semanticCacheEnabled;

    @Value("${eka.search.semantic-cache.threshold:0.95}")
    private double similarityThreshold;

    public <T> Optional<T> get(String query, String mode, int size, Class<T> type) {
        String key = key(query, mode, size);
        String json = redisTemplate.opsForValue().get(key);
        if (json != null) {
            redisTemplate.expire(key, TTL);
            try {
                return Optional.of(objectMapper.readValue(json, type));
            } catch (JsonProcessingException e) {
                return Optional.empty();
            }
        }
        // Semantic cache: check if a similar query was cached
        if (semanticCacheEnabled) {
            return findBySimilarQuery(query, mode, size, type);
        }
        return Optional.empty();
    }

    public <T> void set(String query, String mode, int size, T result) {
        set(query, mode, size, result, TTL);
    }

    public <T> void set(String query, String mode, int size, T result, Duration ttl) {
        try {
            String json = objectMapper.writeValueAsString(result);
            String cacheKey = key(query, mode, size);
            redisTemplate.opsForValue().set(cacheKey, json, ttl);
            // Store embedding index for semantic lookup
            if (semanticCacheEnabled) {
                String qHash = Sha256Utils.sha256(query);
                String embeddingKey = SEMANTIC_INDEX_PREFIX + qHash;
                redisTemplate.opsForValue().set(embeddingKey, cacheKey, ttl);
            }
        } catch (JsonProcessingException e) {
            // cache write failure is non-fatal
        }
    }

    /** Scan cached embeddings for cosine-similarity match. ponytail: KEYS + O(n) scan, upgrade to SCAN + sorted set when cache exceeds ~1K entries and semantic cache is enabled. */
    @SuppressWarnings("unchecked")
    private <T> Optional<T> findBySimilarQuery(String query, String mode, int size, Class<T> type) {
        try {
            float[] queryVec = embeddingService.embed(query).block();
            if (queryVec == null) return Optional.empty();

            // Scan all semantic index keys
            Set<String> keys = redisTemplate.keys(SEMANTIC_INDEX_PREFIX + "*");
            if (keys == null || keys.isEmpty()) return Optional.empty();

            float[] qv = queryVec;
            for (String idxKey : keys) {
                String cachedKey = redisTemplate.opsForValue().get(idxKey);
                if (cachedKey == null) continue;
                // Derive the original query from the cache key to compute its embedding
                // We store the embedding hash in the index key itself
                String storedHash = idxKey.substring(SEMANTIC_INDEX_PREFIX.length());
                // Reconstruct the stored query embedding by hash — for exact match only
                // For cosine similarity, we need the actual embedding vector
                // Store it alongside the index
                String vecJson = redisTemplate.opsForValue().get(SEMANTIC_INDEX_PREFIX + "vec:" + storedHash);
                if (vecJson == null) continue;
                float[] storedVec = objectMapper.readValue(vecJson, float[].class);
                if (cosineSimilarity(qv, storedVec) >= similarityThreshold) {
                    // Cache hit — return stored result
                    String resultJson = redisTemplate.opsForValue().get(cachedKey);
                    if (resultJson != null) {
                        return Optional.of(objectMapper.readValue(resultJson, type));
                    }
                }
            }
        } catch (Exception e) {
            // semantic cache failure is non-fatal — fall through
        }
        return Optional.empty();
    }

    /** Store embedding vector for semantic cache lookup. Called separately after set(). */
    public void storeEmbedding(String query, float[] embedding) {
        if (!semanticCacheEnabled || embedding == null) return;
        try {
            String qHash = Sha256Utils.sha256(query);
            String vecKey = SEMANTIC_INDEX_PREFIX + "vec:" + qHash;
            redisTemplate.opsForValue().set(vecKey, objectMapper.writeValueAsString(embedding), TTL);
        } catch (JsonProcessingException e) {
            // non-fatal
        }
    }

    private static double cosineSimilarity(float[] a, float[] b) {
        double dot = 0, na = 0, nb = 0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        return dot / (Math.sqrt(na) * Math.sqrt(nb));
    }

    private String key(String query, String mode, int size) {
        return PREFIX + Sha256Utils.sha256(query + "|" + mode + "|" + size);
    }
}
