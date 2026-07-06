package com.eka.auth.infrastructure.security;

import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import com.eka.common.domain.enums.Role;
import com.eka.common.util.Sha256Utils;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class JwtAuthFilter implements WebFilter {

    private final JwtService jwtService;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String auth = exchange.getRequest().getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        if (auth == null || !auth.startsWith("Bearer ")) {
            return chain.filter(exchange);
        }

        String token = auth.substring(7);
        try {
            Claims claims = jwtService.validate(token);
            String userId = claims.getSubject();
            String roleStr = claims.get("role", String.class).trim().toUpperCase();
            // Validate role against enum — fail closed on unknown values
            try {
                Role.valueOf(roleStr);
            } catch (IllegalArgumentException e) {
                log.warn("Invalid role in JWT: {}", roleStr);
                exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
                return exchange.getResponse().setComplete();
            }

            var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + roleStr));
            var authentication = new UsernamePasswordAuthenticationToken(
                    userId, null, authorities);

            return chain.filter(exchange)
                    .contextWrite(ReactiveSecurityContextHolder
                            .withAuthentication(authentication));
        } catch (Exception e) {
            log.warn("Invalid JWT: hash={}", Sha256Utils.sha256(token).substring(0, 8));
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();
        }
    }
}
