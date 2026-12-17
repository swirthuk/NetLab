package com.netlab.backend.project.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record UpdateProjectRequest(
        @Size(max = 120, message = "Название проекта должно быть не длиннее 120 символов.")
        String name,

        @Size(max = 1000, message = "Описание должно быть не длиннее 1000 символов.")
        String description,

        @NotNull(message = "Поле expectedVersion обязательно.")
        @PositiveOrZero(message = "Поле expectedVersion не может быть отрицательным.")
        Long expectedVersion
) {
}
