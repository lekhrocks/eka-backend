package com.eka.test.unit.auth;

import com.eka.auth.infrastructure.security.JwtService;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.User;
import com.eka.test.support.TestJwtKeyInitializer;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class JwtServiceTest {

    private JwtService jwtService;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(
                TestJwtKeyInitializer.getPrivateKeyPem(),
                TestJwtKeyInitializer.getPublicKeyPem(),
                24L,
                mock(Environment.class));
    }

    @Test
    void signAndValidateShouldReturnExpectedClaims() {
        var userId = UUID.randomUUID();
        var user = User.builder()
                .id(userId)
                .email("test@example.com")
                .role(Role.DEVELOPER)
                .build();

        String token = jwtService.sign(user);
        assertNotNull(token);

        Claims claims = jwtService.validate(token);
        assertEquals(userId.toString(), claims.getSubject());
        assertEquals("test@example.com", claims.get("email"));
        assertEquals("DEVELOPER", claims.get("role"));
    }

    @Test
    void validateWithInvalidTokenShouldThrowException() {
        assertThrows(Exception.class, () -> jwtService.validate("invalid.token.here"));
    }
}
