package com.eka.auth.infrastructure.security;

import com.eka.auth.infrastructure.oauth2.OAuth2LoginSuccessHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.server.OAuth2AuthorizationRequestRedirectWebFilter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.HttpStatusServerEntryPoint;
import org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.session.WebSessionManager;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Configuration
@EnableWebFluxSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthFilter jwtAuthFilter;

    @Bean
    public BCryptPasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityWebFilterChain securityFilterChain(
            ServerHttpSecurity http,
            Optional<ReactiveClientRegistrationRepository> clientRegistrationRepository,
            Optional<ServerAuthenticationSuccessHandler> successHandlerOpt) {

        http
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            // ponytail: skip HSTS if behind a reverse proxy that handles it
            .headers(headers -> headers.cache().disable())
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint(
                    new HttpStatusServerEntryPoint(HttpStatus.UNAUTHORIZED)))
            .authorizeExchange(auth -> auth
                    .pathMatchers("/api/v1/admin/**").hasRole("ADMIN")
                    .pathMatchers("/api/v1/chat/**", "/api/v1/ai/**")
                            .hasAnyRole("ADMIN", "DEVELOPER")
                    // READ_ONLY may only reach the search endpoint;
                    // ADMIN and DEVELOPER are also permitted here.
                    .pathMatchers("/api/v1/search/**").authenticated()
                    .pathMatchers("/api/v1/auth/login", "/api/v1/auth/register",
                            "/oauth2/**", "/login/**",
                            "/actuator/health", "/actuator/info").permitAll()
                    .anyExchange().authenticated()
            )
            .addFilterAt(jwtAuthFilter, SecurityWebFiltersOrder.AUTHENTICATION);

        // Only configure OAuth2 login when a ClientRegistrationRepository is available.
        if (clientRegistrationRepository.isPresent()) {
            http.oauth2Login(login -> {
                login.clientRegistrationRepository(clientRegistrationRepository.get());
                // Wire the JWT-minting success handler if the bean is present
                successHandlerOpt.ifPresent(sh -> login.authenticationSuccessHandler(sh));
            });
        }

        return http.build();
    }

    @Bean
    public org.springframework.web.server.WebFilter hstsFilter() {
        // ponytail: skip if behind a reverse proxy that handles HSTS
        return (exchange, chain) -> {
            exchange.getResponse().getHeaders().add(
                    "Strict-Transport-Security",
                    "max-age=31536000; includeSubDomains");
            return chain.filter(exchange);
        };
    }

    @Bean
    CorsWebFilter corsWebFilter(
            @Value("${eka.cors.allowed-origins:http://localhost:5173,http://localhost:3000}") String allowedOrigins) {
        return new CorsWebFilter(corsConfigurationSource(allowedOrigins));
    }

    private CorsConfigurationSource corsConfigurationSource() {
        return corsConfigurationSource(null);
    }

    private CorsConfigurationSource corsConfigurationSource(String allowedOrigins) {
        List<String> origins = allowedOrigins != null
                ? List.of(allowedOrigins.split(","))
                : List.of("http://localhost:5173", "http://localhost:3000");
        return new CorsConfigurationSource() {
            @Override
            public CorsConfiguration getCorsConfiguration(ServerWebExchange exchange) {
                CorsConfiguration cfg = new CorsConfiguration();
                cfg.setAllowedOrigins(origins);
                cfg.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
                cfg.setAllowedHeaders(Collections.singletonList("*"));
                cfg.setAllowCredentials(true);
                return cfg;
            }
        };
    }
}
