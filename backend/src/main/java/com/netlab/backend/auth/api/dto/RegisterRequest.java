package com.netlab.backend.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Имя пользователя обязательно.")
        @Size(max = 50, message = "Имя пользователя должно быть не длиннее 50 символов.")
        String username,

        @NotBlank(message = "Пароль обязателен.")
        @Size(min = 10, max = 72, message = "Пароль должен содержать от 10 до 72 символов.")
        String password
) {
}
