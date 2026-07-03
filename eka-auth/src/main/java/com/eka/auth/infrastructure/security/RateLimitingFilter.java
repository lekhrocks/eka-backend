package com.eka.auth.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
@ConditionalOnProperty(value = "eka.rate-limiting.enabled", havingValue = "true")
@RequiredArgsConstructor
public class RateLimitingFilter implements WebFilter {

    private final RateLimitChecker rateLimitChecker;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!exchange.getRequest().getURI().getPath().startsWith("/api/")) {
            return chain.filter(exchange);
        }
        return exchange.getPrincipal()
                .map(p -> p.getName())
                .defaultIfEmpty("anonymous")
                .flatMap(userId -> {
                    String path = exchange.getRequest().getURI().getPath();
                    return rateLimitChecker.isAllowed(userId, path)
                            .flatMap(allowed -> {
                                if (!allowed) {
                                    exchange.getResponse().setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
                                    exchange.getResponse().getHeaders().add("Retry-After", "60");
                                    return exchange.getResponse().setComplete();
                                }
                                return chain.filter(exchange);
                            });
                });
    }
}
