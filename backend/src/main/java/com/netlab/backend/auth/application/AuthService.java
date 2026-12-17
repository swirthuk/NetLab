package com.netlab.backend.auth.application;

import com.netlab.backend.auth.api.dto.LoginRequest;
import com.netlab.backend.auth.api.dto.RegisterRequest;
import com.netlab.backend.auth.api.dto.UserResponse;
import com.netlab.backend.auth.domain.PasswordPolicy;
import com.netlab.backend.auth.domain.User;
import com.netlab.backend.auth.domain.UsernamePolicy;
import com.netlab.backend.auth.persistence.UserRepository;
import com.netlab.backend.common.web.ApiException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final Clock clock;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.clock = clock;
    }

    @Transactional
    public UserResponse register(RegisterRequest request) {
        String username = UsernamePolicy.normalize(request.username());
        UsernamePolicy.validateNormalized(username);
        PasswordPolicy.validate(request.password());

        if (userRepository.existsByUsername(username)) {
            throw usernameTaken();
        }

        LocalDateTime now = LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
        User user = new User(username, passwordEncoder.encode(request.password()), now);
        try {
            User saved = userRepository.saveAndFlush(user);
            return new UserResponse(saved.getId(), saved.getUsername());
        } catch (DataIntegrityViolationException exception) {
            throw usernameTaken();
        }
    }

    public Authentication authenticate(LoginRequest request) {
        String username = UsernamePolicy.normalize(request.username());
        try {
            return authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(username, request.password())
            );
        } catch (AuthenticationException exception) {
            throw ApiException.unauthorized("INVALID_CREDENTIALS", "Неверное имя пользователя или пароль.");
        }
    }

    @Transactional(readOnly = true)
    public UserResponse findByUsername(String rawUsername) {
        String username = UsernamePolicy.normalize(rawUsername);
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> ApiException.unauthorized("UNAUTHORIZED", "Требуется вход в систему."));
        return new UserResponse(user.getId(), user.getUsername());
    }

    private static ApiException usernameTaken() {
        return ApiException.conflict("USERNAME_TAKEN", "Имя пользователя уже занято.");
    }
}
