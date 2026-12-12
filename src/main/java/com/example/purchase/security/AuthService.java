
package com.example.purchase.security;

import com.example.purchase.client.AppUserJdbcRepository;
import com.example.purchase.domain.AppUser;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AuthService {

    private final AppUserJdbcRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(
            AppUserJdbcRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public AppUser register(String username, String password) {

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Username is required");
        }

        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters"
            );
        }

        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException(
                    "Username already exists"
            );
        }

        AppUser user = new AppUser(
                UUID.randomUUID(),
                username.trim(),
                passwordEncoder.encode(password),
                "REQUESTER",
                null
        );

        userRepository.insert(user);

        return user;
    }
}
