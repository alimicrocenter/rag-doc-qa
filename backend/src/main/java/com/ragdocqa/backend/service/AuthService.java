package com.ragdocqa.backend.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.ragdocqa.backend.dto.AuthRequest;
import com.ragdocqa.backend.dto.UserResponse;
import com.ragdocqa.backend.exception.EmailTakenException;
import com.ragdocqa.backend.model.User;
import com.ragdocqa.backend.repository.UserRepository;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserResponse register(AuthRequest request) {
        // BCrypt allows 72 bytes, and Arabic letters are 2 bytes each
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password is too long");
        }
        String email = normalize(request.email());
        if (userRepository.existByEmail(email)) {
            throw new EmailTakenException(email);
        }
        User user = new User(email, passwordEncoder.encode(request.password()));
        return UserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public UserResponse login(AuthRequest request) {
        User user = userRepository.findByEmail(normalize(request.email()))
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Wrong email or password"));
        return UserResponse.from(user);
    }

    // "Ali@Mail.com" and "ali@mail.com" are the same account
    private static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}