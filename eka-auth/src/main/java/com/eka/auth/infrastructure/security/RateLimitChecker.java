package com.eka.auth.infrastructure.security;

import reactor.core.publisher.Mono;

@FunctionalInterface
public interface RateLimitChecker {
    Mono<Boolean> isAllowed(String userId, String path);
}
