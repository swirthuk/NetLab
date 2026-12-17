package com.netlab.backend.project.application;

import com.netlab.backend.auth.domain.User;
import com.netlab.backend.auth.persistence.UserRepository;
import com.netlab.backend.common.web.ApiException;
import com.netlab.backend.project.api.dto.CreateProjectRequest;
import com.netlab.backend.project.api.dto.ProjectResponse;
import com.netlab.backend.project.api.dto.UpdateProjectRequest;
import com.netlab.backend.project.domain.Project;
import com.netlab.backend.project.persistence.ProjectRepository;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectService {

    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public ProjectService(ProjectRepository projectRepository, UserRepository userRepository, Clock clock) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(Long ownerId) {
        return projectRepository.findAllByOwnerIdOrderByUpdatedAtDesc(ownerId).stream()
                .map(ProjectResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ProjectResponse get(Long ownerId, Long projectId) {
        return ProjectResponse.from(findOwned(ownerId, projectId));
    }

    @Transactional
    public ProjectResponse create(Long ownerId, CreateProjectRequest request) {
        String name = normalizeRequiredName(request.name());
        String description = normalizeDescription(request.description());

        if (projectRepository.existsByOwnerIdAndNameIgnoreCase(ownerId, name)) {
            throw nameTaken();
        }

        User owner = userRepository.getReferenceById(ownerId);
        LocalDateTime now = now();
        Project project = new Project(owner, name, description, now);
        try {
            Project saved = projectRepository.saveAndFlush(project);
            return ProjectResponse.from(saved);
        } catch (DataIntegrityViolationException exception) {
            throw nameTaken();
        }
    }

    @Transactional
    public ProjectResponse update(Long ownerId, Long projectId, UpdateProjectRequest request) {
        Project current = findOwned(ownerId, projectId);
        long expectedVersion = request.expectedVersion();

        if (current.getVersion() != expectedVersion) {
            throw versionConflict();
        }

        String newName = request.name() != null ? normalizeRequiredName(request.name()) : current.getName();
        String newDescription = request.description() != null
                ? normalizeDescription(request.description())
                : current.getDescription();

        if (!newName.equalsIgnoreCase(current.getName())
                && projectRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(ownerId, newName, projectId)) {
            throw nameTaken();
        }

        int updated;
        try {
            updated = projectRepository.updateDetails(
                    projectId,
                    ownerId,
                    expectedVersion,
                    newName,
                    newDescription,
                    now()
            );
        } catch (DataIntegrityViolationException exception) {
            throw nameTaken();
        }

        if (updated == 0) {
            throw versionConflict();
        }

        return ProjectResponse.from(findOwned(ownerId, projectId));
    }

    @Transactional
    public void delete(Long ownerId, Long projectId, long expectedVersion) {
        if (expectedVersion < 0) {
            throw ApiException.badRequest("VALIDATION_FAILED", "Поле expectedVersion не может быть отрицательным.");
        }

        int deleted = projectRepository.deleteOwned(projectId, ownerId, expectedVersion);
        if (deleted == 0) {
            if (!projectRepository.existsByIdAndOwnerId(projectId, ownerId)) {
                throw projectNotFound();
            }
            throw versionConflict();
        }
    }

    private Project findOwned(Long ownerId, Long projectId) {
        return projectRepository.findByIdAndOwnerId(projectId, ownerId)
                .orElseThrow(ProjectService::projectNotFound);
    }

    private LocalDateTime now() {
        return LocalDateTime.ofInstant(clock.instant(), ZoneOffset.UTC).truncatedTo(ChronoUnit.MICROS);
    }

    private static String normalizeRequiredName(String rawName) {
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty() || name.length() > 120) {
            throw ApiException.badRequest(
                    "VALIDATION_FAILED",
                    "Название проекта должно содержать от 1 до 120 символов."
            );
        }
        return name;
    }

    private static String normalizeDescription(String rawDescription) {
        if (rawDescription == null) {
            return null;
        }
        String description = rawDescription.trim();
        if (description.length() > 1000) {
            throw ApiException.badRequest(
                    "VALIDATION_FAILED",
                    "Описание должно быть не длиннее 1000 символов."
            );
        }
        return description.isEmpty() ? null : description;
    }

    private static ApiException projectNotFound() {
        return ApiException.notFound("PROJECT_NOT_FOUND", "Проект не найден.");
    }

    private static ApiException nameTaken() {
        return ApiException.conflict("PROJECT_NAME_TAKEN", "Проект с таким названием уже существует.");
    }

    private static ApiException versionConflict() {
        return ApiException.conflict(
                "PROJECT_VERSION_CONFLICT",
                "Проект уже изменён в другом месте. Обновите данные и повторите попытку."
        );
    }
}
