package com.netlab.backend.auth.domain;

import com.netlab.backend.common.web.ApiException;

/**
 * Длина пароля ограничена 10…72 символами: BCrypt использует не более 72 байт.
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 10;
    public static final int MAX_LENGTH = 72;

    private PasswordPolicy() {
    }

    public static void validate(String password) {
        if (password == null || password.isBlank()) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Пароль обязателен.");
        }
        if (password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw ApiException.badRequest(
                    "VALIDATION_FAILED",
                    "Пароль должен содержать от " + MIN_LENGTH + " до " + MAX_LENGTH + " символов."
            );
        }
    }
}
