package com.ragdocqa.backend.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;

import com.ragdocqa.backend.dto.AuthRequest;
import com.ragdocqa.backend.exception.EmailTakenException;
import com.ragdocqa.backend.model.User;
import com.ragdocqa.backend.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtEncoder jwtEncoder;
    @InjectMocks AuthService authService; // built with the three mocks above

    @Test
    void registerRefusesATakenEmail() {
        when(userRepository.existsByEmail("ali@mail.com")).thenReturn(true); // "Ali@Mail.com" is the same account

        assertThatThrownBy(() -> authService.register(new AuthRequest("Ali@Mail.com", "secret123")))
                .isInstanceOf(EmailTakenException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginRefusesAWrongPassword() {
        User ali = new User("ali@mail.com", "hash");
        when(userRepository.findByEmail("ali@mail.com")).thenReturn(Optional.of(ali));
        when(passwordEncoder.matches("wrong", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new AuthRequest("ali@mail.com", "wrong")))
                .isInstanceOf(BadCredentialsException.class);
    }
}