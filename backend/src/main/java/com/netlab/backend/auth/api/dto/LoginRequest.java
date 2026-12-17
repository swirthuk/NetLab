package com.netlab.backend.auth.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank(message = "Имя пользователя обязательно.")
        @Size(max = 50, message = "Имя пользователя должно быть не длиннее 50 символов.")
        String username,

        @NotBlank(message = "Пароль обязателен.")
        @Size(max = 72, message = "Пароль должен быть не длиннее 72 символов.")
        String password
) {
}
