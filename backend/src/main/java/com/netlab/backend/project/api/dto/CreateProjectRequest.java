package com.netlab.backend.project.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank(message = "Название проекта обязательно.")
        @Size(max = 120, message = "Название проекта должно быть не длиннее 120 символов.")
        String name,

        @Size(max = 1000, message = "Описание должно быть не длиннее 1000 символов.")
        String description
) {
}
