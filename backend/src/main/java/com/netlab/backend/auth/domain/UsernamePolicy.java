package com.netlab.backend.auth.domain;

import com.netlab.backend.common.web.ApiException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Правила имени пользователя: нормализация (trim + нижний регистр) и допустимый формат.
 */
public final class UsernamePolicy {

    public static final int MIN_LENGTH = 3;
    public static final int MAX_LENGTH = 50;
    private static final Pattern ALLOWED = Pattern.compile("^[a-z0-9_.-]{3,50}$");

    private UsernamePolicy() {
    }

    public static String normalize(String rawUsername) {
        if (rawUsername == null) {
            return "";
        }
        return rawUsername.trim().toLowerCase(Locale.ROOT);
    }

    public static void validateNormalized(String username) {
        if (username == null || !ALLOWED.matcher(username).matches()) {
            throw ApiException.badRequest(
                    "VALIDATION_FAILED",
                    "Имя пользователя должно содержать от 3 до 50 символов: латинские буквы, цифры, _, ., -."
            );
        }
    }
}
