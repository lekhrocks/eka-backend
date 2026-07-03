package com.eka.auth.domain.service;

import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.common.domain.enums.Role;
import com.eka.common.domain.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;

    @Transactional
    public User findOrCreate(String email, String name, String provider) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(
                        User.builder()
                                .email(email)
                                .name(name)
                                .provider(provider)
                                .role(Role.DEVELOPER)
                                .build()
                ));
    }
}
