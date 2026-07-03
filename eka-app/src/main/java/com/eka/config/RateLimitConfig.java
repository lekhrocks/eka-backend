package com.eka.config;

import com.eka.auth.infrastructure.security.RateLimitChecker;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;

@Configuration
public class RateLimitConfig {

    @Bean
    @ConditionalOnProperty(value = "eka.rate-limiting.enabled", havingValue = "true")
    public RateLimitChecker rateLimitChecker(
            StringRedisTemplate redisTemplate,
            @Value("${eka.rate-limiting.default-limit:100}") int defaultLimit,
            @Value("${eka.rate-limiting.window-seconds:60}") int windowSeconds) {
        return (userId, path) -> {
            String key = "rate:" + userId + ":" + path.replaceAll("[^a-zA-Z0-9]", "_");
            Long count = redisTemplate.opsForValue().increment(key);
            if (count == null) count = 1L;
            // ponytail: race condition on first request — two concurrent requests may both set TTL
            if (count == 1) {
                redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
            }
            return reactor.core.publisher.Mono.just(count <= defaultLimit);
        };
    }
}
