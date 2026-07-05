package com.eka.auth.infrastructure.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.core.Authentication;

import java.util.List;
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
        String path = exchange.getRequest().getURI().getPath();
        return exchange.getPrincipal()
                .defaultIfEmpty(new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(
                        "anonymous", null, List.of()))
                .flatMap(p -> {
                    String userId = p.getName();
                    Authentication auth = p instanceof Authentication a ? a : null;
                    String role = auth != null ? auth.getAuthorities().stream()
                            .findFirst()
                            .map(a -> a.getAuthority().replace("ROLE_", ""))
                            .orElse("READ_ONLY") : "READ_ONLY";
                    return rateLimitChecker.isAllowed(userId, path, role)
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
