package com.eka.test.support;

import com.eka.auth.infrastructure.security.JwtService;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.LlmPort;
import jakarta.persistence.EntityManager;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.core.env.Environment;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.mockito.Mockito.mock;

@TestConfiguration
public class TestBeansConfig {

    @Bean
    @Primary
    public LlmPort mockLlmPort() {
        return new MockLlmAdapter();
    }

    @Bean
    @Primary
    public EmbeddingPort mockEmbeddingPort() {
        return new MockEmbeddingAdapter();
    }

    @Bean
    @Primary
    public StringRedisTemplate stringRedisTemplate() {
        return mock(StringRedisTemplate.class);
    }

    @Bean
    @Primary
    public EntityManager entityManager() {
        return mock(EntityManager.class);
    }

    @Bean
    @Primary
    public Environment environment() {
        return mock(Environment.class);
    }

    @Bean
    @Primary
    public JwtService jwtService(Environment environment) {
        return new JwtService(
                TestJwtKeyInitializer.getPrivateKeyPem(),
                TestJwtKeyInitializer.getPublicKeyPem(),
                24L,
                environment);
    }
}
