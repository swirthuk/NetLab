package com.netlab.backend.auth.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.netlab.backend.auth.api.dto.LoginRequest;
import com.netlab.backend.auth.api.dto.RegisterRequest;
import com.netlab.backend.auth.api.dto.UserResponse;
import com.netlab.backend.auth.domain.User;
import com.netlab.backend.auth.persistence.UserRepository;
import com.netlab.backend.common.web.ApiException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private AuthenticationManager authenticationManager;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, clock);
    }

    @Test
    void registerNormalizesUsernameAndStoresHash() {
        when(userRepository.existsByUsername("student1")).thenReturn(false);
        when(passwordEncoder.encode("correct-horse-battery")).thenReturn("$2a$12$hash");
        when(userRepository.saveAndFlush(any(User.class))).thenAnswer(invocation -> {
            User user = invocation.getArgument(0);
            ReflectionTestUtils.setField(user, "id", 42L);
            return user;
        });

        UserResponse response = authService.register(
                new RegisterRequest("  Student1  ", "correct-horse-battery")
        );

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).saveAndFlush(captor.capture());
        User saved = captor.getValue();
        assertEquals("student1", saved.getUsername());
        assertEquals("$2a$12$hash", saved.getPasswordHash());
        assertEquals(LocalDateTime.of(2026, 1,2,3,4,5), saved.getCreatedAt());
        assertEquals(42L, response.id());
        assertEquals("student1", response.username());
    }

    @Test
    void registerRejectsDuplicateUsername() {
        when(userRepository.existsByUsername("student1")).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> authService.register(new RegisterRequest("Student1", "correct-horse-battery")));

        assertEquals(409, exception.getStatus().value());
        assertEquals("USERNAME_TAKEN", exception.getCode());
        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerRejectsInvalidUsernameAndPasswordBeforeSaving() {
        ApiException invalidUsername = assertThrows(ApiException.class,
                () -> authService.register(new RegisterRequest("a!", "correct-horse-battery")));
        assertEquals(400, invalidUsername.getStatus().value());
        assertEquals("VALIDATION_FAILED", invalidUsername.getCode());

        ApiException invalidPassword = assertThrows(ApiException.class,
                () -> authService.register(new RegisterRequest("student1", "short")));
        assertEquals(400, invalidPassword.getStatus().value());
        assertEquals("VALIDATION_FAILED", invalidPassword.getCode());

        verify(userRepository, never()).saveAndFlush(any());
    }

    @Test
    void authenticateNormalizesUsernameAndReturnsAuthentication() {
        Authentication authentication = UsernamePasswordAuthenticationToken.authenticated("student1", null, java.util.List.of());
        when(authenticationManager.authenticate(any(Authentication.class))).thenReturn(authentication);

        Authentication result = authService.authenticate(new LoginRequest("  Student1 ", "correct-horse-battery"));

        assertEquals(authentication, result);
        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        assertEquals("student1", captor.getValue().getName());
        assertEquals("correct-horse-battery", captor.getValue().getCredentials());
    }

    @Test
    void authenticateHidesWhetherUserExists() {
        when(authenticationManager.authenticate(any(Authentication.class)))
                .thenThrow(new BadCredentialsException("bad credentials"));

        ApiException exception = assertThrows(ApiException.class,
                () -> authService.authenticate(new LoginRequest("unknown", "wrong-password")));

        assertEquals(401, exception.getStatus().value());
        assertEquals("INVALID_CREDENTIALS", exception.getCode());
        assertEquals("Неверное имя пользователя или пароль.", exception.getMessage());
    }

    @Test
    void findByUsernameReturnsCurrentUser() {
        User user = new User("student1", "hash", LocalDateTime.now(ZoneOffset.UTC));
        ReflectionTestUtils.setField(user, "id", 7L);
        when(userRepository.findByUsername("student1")).thenReturn(Optional.of(user));

        UserResponse response = authService.findByUsername(" Student1 ");

        assertEquals(7L, response.id());
        assertEquals("student1", response.username());
    }
}
