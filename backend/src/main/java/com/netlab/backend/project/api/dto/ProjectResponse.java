package com.netlab.backend.project.api.dto;

import com.netlab.backend.project.domain.Project;
import java.time.Instant;
import java.time.ZoneOffset;

public record ProjectResponse(
        Long id,
        String name,
        String description,
        long version,
        Instant createdAt,
        Instant updatedAt
) {

    public static ProjectResponse from(Project project) {
        return new ProjectResponse(
                project.getId(),
                project.getName(),
                project.getDescription(),
                project.getVersion(),
                project.getCreatedAt().toInstant(ZoneOffset.UTC),
                project.getUpdatedAt().toInstant(ZoneOffset.UTC)
        );
    }
}
