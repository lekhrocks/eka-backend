package com.eka.config;

import com.eka.auth.infrastructure.security.RateLimitChecker;
import com.eka.common.util.Sha256Utils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.time.Duration;
import java.util.Map;

@Configuration
public class RateLimitConfig {

    @Bean
    @ConditionalOnProperty(value = "eka.rate-limiting.enabled", havingValue = "true")
    public RateLimitChecker rateLimitChecker(
            StringRedisTemplate redisTemplate,
            @Value("${eka.rate-limiting.default-limit:100}") int defaultLimit,
            @Value("${eka.rate-limiting.window-seconds:60}") int windowSeconds,
            @Value("#{${eka.rate-limiting.limits:{}}}") Map<String, Integer> roleLimits) {
        return new RateLimitChecker() {
            @Override
            public reactor.core.publisher.Mono<Boolean> isAllowed(String userId, String path) {
                return isAllowed(userId, path, null);
            }

            @Override
            public reactor.core.publisher.Mono<Boolean> isAllowed(String userId, String path, String role) {
                int limit = role != null && roleLimits.containsKey(role)
                        ? roleLimits.get(role)
                        : defaultLimit;
                String key = "rate:" + userId + ":" + Sha256Utils.sha256(path);
                Long count = redisTemplate.opsForValue().increment(key);
                if (count == null) count = 1L;
                // ponytail: extend TTL on every request to prevent permanent lockout on crash after INCR
                redisTemplate.expire(key, Duration.ofSeconds(windowSeconds));
                return reactor.core.publisher.Mono.just(count <= limit);
            }
        };
    }
}
