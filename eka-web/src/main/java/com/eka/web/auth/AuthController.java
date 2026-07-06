package com.eka.web.auth;

import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.auth.infrastructure.security.JwtService;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final BCryptPasswordEncoder passwordEncoder;

    /** Register a new local user — restricted to ADMIN role. */
    @PostMapping("/register")
    public Mono<Map<String, String>> register(@Valid @RequestBody RegisterRequest request) {
        return Mono.fromCallable(() -> {
            if (userRepository.findByEmail(request.email()).isPresent()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
            }
            User user = userRepository.save(User.builder()
                    .email(request.email())
                    .name(request.name())
                    .passwordHash(passwordEncoder.encode(request.password()))
                    .provider("local")
                    .role(request.role() != null ? request.role() : Role.DEVELOPER)
                    .build());
            String token = jwtService.sign(user);
            return Map.of("token", token, "email", user.getEmail(), "role", user.getRole().name());
        });
    }

    /** Login with email + password. */
    @PostMapping("/login")
    public Mono<Map<String, String>> login(@Valid @RequestBody LoginRequest request) {
        return Mono.fromCallable(() -> {
            User user = userRepository.findByEmail(request.email())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password"));
            if (user.getPasswordHash() == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "This account uses OAuth2. Sign in with " + user.getProvider() + " instead.");
            }
            if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid email or password");
            }
            String token = jwtService.sign(user);
            return Map.of("token", token, "email", user.getEmail(), "role", user.getRole().name());
        });
    }

    public record RegisterRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 2) String name,
            @NotBlank @Size(min = 6) String password,
            Role role
    ) {}

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank String password
    ) {}
}
