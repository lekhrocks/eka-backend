package com.eka.web.admin;

import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
public class UserController {

    private final UserRepository userRepository;

    /**
     * GET /api/v1/admin/users
     * Lists all registered users. ADMIN role only (enforced by SecurityConfig).
     */
    @GetMapping
    public Flux<User> list() {
        return Flux.fromIterable(userRepository.findAll());
    }

    /**
     * PATCH /api/v1/admin/users/{id}/role
     * Changes a user's RBAC role. ADMIN role only.
     *
     * Request body: {"role": "DEVELOPER"}
     */
    @PatchMapping("/{id}/role")
    public Mono<User> updateRole(@PathVariable UUID id,
                                  @Valid @RequestBody RoleUpdateRequest request) {
        return Mono.fromCallable(() -> {
            User user = userRepository.findById(id)
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND, "User not found: " + id));
            user.setRole(request.role());
            return userRepository.save(user);
        });
    }

    /** Request body DTO for role update. */
    public record RoleUpdateRequest(@NotNull Role role) {}
}
