package com.eka.auth.infrastructure.oauth2;

import com.eka.auth.domain.service.UserService;
import com.eka.auth.infrastructure.security.JwtService;
import com.eka.common.domain.model.User;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.net.URI;
import java.util.List;
import java.util.Set;

/**
 * Mints a JWT after a successful OAuth2 login and delivers it to the client.
 *
 * Delivery mode is controlled by {@code eka.oauth2.token-delivery}:
 *   - {@code redirect} (default): 302 to {eka.oauth2.frontend-url}/#token=<jwt>
 *   - {@code json}: 200 OK with body {"token":"<jwt>"}
 */
@Component
@Slf4j
@RequiredArgsConstructor
public class OAuth2LoginSuccessHandler implements ServerAuthenticationSuccessHandler {

    private final UserService userService;
    private final JwtService jwtService;

    @Value("${eka.oauth2.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${eka.oauth2.token-delivery:json}")
    private String tokenDelivery;

    @Value("${eka.oauth2.allowed-frontend-urls:http://localhost:5173,http://localhost:3000}")
    private String allowedFrontendUrls;

    private Set<String> allowedFrontends;

    @PostConstruct
    void validateConfig() {
        allowedFrontends = Set.copyOf(List.of(allowedFrontendUrls.split(",")));
        if (!allowedFrontends.contains(frontendUrl)) {
            throw new IllegalStateException(
                    "eka.oauth2.frontend-url is not in eka.oauth2.allowed-frontend-urls: "
                    + frontendUrl + " not in " + allowedFrontends);
        }
    }

    @Override
    public Mono<Void> onAuthenticationSuccess(WebFilterExchange webFilterExchange, Authentication authentication) {
        return Mono.fromCallable(() -> {
                    OidcUser oidc = (OidcUser) authentication.getPrincipal();
                    String email = oidc.getEmail();
                    String name = oidc.getFullName() != null ? oidc.getFullName() : oidc.getGivenName();
                    String provider = oidc.getIssuer().toString();
                    final User user = userService.findOrCreate(email, name, provider);
                    final String token = jwtService.sign(user);
                    return token;
                })
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(token -> {
                    var exchange = webFilterExchange.getExchange();
                    if ("json".equalsIgnoreCase(tokenDelivery)) {
                        return jsonResponse(exchange, token);
                    }
                    return redirectResponse(exchange, token);
                });
    }

    private Mono<Void> redirectResponse(org.springframework.web.server.ServerWebExchange exchange, String token) {
        exchange.getResponse().setStatusCode(HttpStatus.FOUND);
        exchange.getResponse().getHeaders().setLocation(
                URI.create(frontendUrl + "/#token=" + token));
        return exchange.getResponse().setComplete();
    }

    private Mono<Void> jsonResponse(org.springframework.web.server.ServerWebExchange exchange, String token) {
        exchange.getResponse().setStatusCode(HttpStatus.OK);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        exchange.getResponse().getHeaders().set("Referrer-Policy", "no-referrer");
        String body = "{\"token\":\"" + token + "\"}";
        var buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }
}
