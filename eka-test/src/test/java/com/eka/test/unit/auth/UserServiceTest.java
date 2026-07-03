package com.eka.test.unit.auth;

import com.eka.auth.domain.service.UserService;
import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock private UserRepository userRepository;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository);
    }

    @Test
    void findOrCreateWhenUserExistsShouldReturnExisting() {
        var existing = User.builder()
                .id(UUID.randomUUID())
                .email("existing@example.com")
                .name("Existing")
                .role(Role.DEVELOPER)
                .build();
        when(userRepository.findByEmail("existing@example.com")).thenReturn(Optional.of(existing));

        User result = userService.findOrCreate("existing@example.com", "Existing", "github");

        assertSame(existing, result);
        verify(userRepository, never()).save(any());
    }

    @Test
    void findOrCreateWhenUserNotFoundShouldCreateNew() {
        when(userRepository.findByEmail("new@example.com")).thenReturn(Optional.empty());
        var saved = User.builder()
                .id(UUID.randomUUID())
                .email("new@example.com")
                .name("New")
                .role(Role.DEVELOPER)
                .provider("google")
                .build();
        when(userRepository.save(any())).thenReturn(saved);

        User result = userService.findOrCreate("new@example.com", "New", "google");

        assertNotNull(result);
        assertEquals("new@example.com", result.getEmail());
        assertEquals(Role.DEVELOPER, result.getRole());
        verify(userRepository).save(any());
    }
}
