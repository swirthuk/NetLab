package com.netlab.backend.project.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.netlab.backend.auth.domain.User;
import com.netlab.backend.auth.persistence.UserRepository;
import com.netlab.backend.common.web.ApiException;
import com.netlab.backend.project.api.dto.CreateProjectRequest;
import com.netlab.backend.project.api.dto.ProjectResponse;
import com.netlab.backend.project.api.dto.UpdateProjectRequest;
import com.netlab.backend.project.domain.Project;
import com.netlab.backend.project.persistence.ProjectRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectServiceTest {

    private static final Long OWNER_ID = 10L;
    private static final Long PROJECT_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private UserRepository userRepository;

    private ProjectService projectService;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
        projectService = new ProjectService(projectRepository, userRepository, clock);
    }

    @Test
    void listReturnsOnlyProjectsOfOwner() {
        Project project = project(1L, "Сеть кампуса", "Описание", 0L);
        when(projectRepository.findAllByOwnerIdOrderByUpdatedAtDesc(OWNER_ID)).thenReturn(List.of(project));

        List<ProjectResponse> result = projectService.list(OWNER_ID);

        assertEquals(1, result.size());
        assertEquals("Сеть кампуса", result.getFirst().name());
        verify(projectRepository).findAllByOwnerIdOrderByUpdatedAtDesc(OWNER_ID);
    }

    @Test
    void createTrimsFieldsAndStartsAtVersionZero() {
        User owner = owner();
        when(projectRepository.existsByOwnerIdAndNameIgnoreCase(OWNER_ID, "Лаборатория 1")).thenReturn(false);
        when(userRepository.getReferenceById(OWNER_ID)).thenReturn(owner);
        when(projectRepository.saveAndFlush(any(Project.class))).thenAnswer(invocation -> {
            Project project = invocation.getArgument(0);
            ReflectionTestUtils.setField(project, "id", 5L);
            return project;
        });

        ProjectResponse response = projectService.create(
                OWNER_ID,
                new CreateProjectRequest("  Лаборатория 1  ", "   ")
        );

        ArgumentCaptor<Project> captor = ArgumentCaptor.forClass(Project.class);
        verify(projectRepository).saveAndFlush(captor.capture());
        Project saved = captor.getValue();
        assertEquals("Лаборатория 1", saved.getName());
        assertNull(saved.getDescription());
        assertEquals(0L, saved.getVersion());
        assertEquals(NOW, saved.getCreatedAt());
        assertEquals(NOW, saved.getUpdatedAt());
        assertEquals(5L, response.id());
        assertEquals(0L, response.version());
    }

    @Test
    void createRejectsDuplicateName() {
        when(projectRepository.existsByOwnerIdAndNameIgnoreCase(OWNER_ID, "Лаборатория 1")).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.create(OWNER_ID, new CreateProjectRequest("Лаборатория 1", null)));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_NAME_TAKEN", exception.getCode());
        verify(projectRepository, never()).saveAndFlush(any());
    }

    @Test
    void createConvertsDatabaseRaceIntoNameConflict() {
        when(projectRepository.existsByOwnerIdAndNameIgnoreCase(OWNER_ID, "Лаборатория 1")).thenReturn(false);
        when(userRepository.getReferenceById(OWNER_ID)).thenReturn(owner());
        when(projectRepository.saveAndFlush(any(Project.class)))
                .thenThrow(new DataIntegrityViolationException("duplicate"));

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.create(OWNER_ID, new CreateProjectRequest("Лаборатория 1", null)));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_NAME_TAKEN", exception.getCode());
    }

    @Test
    void getReturnsNotFoundForMissingOrForeignProject() {
        when(projectRepository.findByIdAndOwnerId(PROJECT_ID, OWNER_ID)).thenReturn(Optional.empty());

        ApiException exception = assertThrows(ApiException.class, () -> projectService.get(OWNER_ID, PROJECT_ID));

        assertEquals(404, exception.getStatus().value());
        assertEquals("PROJECT_NOT_FOUND", exception.getCode());
    }

    @Test
    void updateRejectsStaleVersionWithoutWriting() {
        when(projectRepository.findByIdAndOwnerId(PROJECT_ID, OWNER_ID))
                .thenReturn(Optional.of(project(PROJECT_ID, "Старое имя", null, 2L)));

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.update(OWNER_ID, PROJECT_ID, new UpdateProjectRequest("Новое имя", null, 1L)));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_VERSION_CONFLICT", exception.getCode());
        verify(projectRepository, never()).updateDetails(any(), any(), anyLong(), any(), any(), any());
    }

    @Test
    void updateRejectsNameTakenByAnotherProject() {
        when(projectRepository.findByIdAndOwnerId(PROJECT_ID, OWNER_ID))
                .thenReturn(Optional.of(project(PROJECT_ID, "Старое имя", null, 2L)));
        when(projectRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(OWNER_ID, "Занятое имя", PROJECT_ID))
                .thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.update(OWNER_ID, PROJECT_ID, new UpdateProjectRequest("Занятое имя", null, 2L)));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_NAME_TAKEN", exception.getCode());
        verify(projectRepository, never()).updateDetails(any(), any(), anyLong(), any(), any(), any());
    }

    @Test
    void updateUsesConditionalUpdateAndReturnsNewVersion() {
        Project current = project(PROJECT_ID, "Старое имя", "Старое описание", 2L);
        Project updated = project(PROJECT_ID, "Новое имя", null, 3L);
        when(projectRepository.findByIdAndOwnerId(PROJECT_ID, OWNER_ID))
                .thenReturn(Optional.of(current), Optional.of(updated));
        when(projectRepository.existsByOwnerIdAndNameIgnoreCaseAndIdNot(OWNER_ID, "Новое имя", PROJECT_ID))
                .thenReturn(false);
        when(projectRepository.updateDetails(
                eq(PROJECT_ID), eq(OWNER_ID), eq(2L), eq("Новое имя"), isNull(), eq(NOW)
        )).thenReturn(1);

        ProjectResponse response = projectService.update(
                OWNER_ID,
                PROJECT_ID,
                new UpdateProjectRequest("  Новое имя  ", "", 2L)
        );

        assertEquals("Новое имя", response.name());
        assertNull(response.description());
        assertEquals(3L, response.version());
        verify(projectRepository).updateDetails(PROJECT_ID, OWNER_ID, 2L, "Новое имя", null, NOW);
    }

    @Test
    void updateReportsConflictWhenConditionalUpdateLosesRace() {
        Project current = project(PROJECT_ID, "Старое имя", null, 2L);
        when(projectRepository.findByIdAndOwnerId(PROJECT_ID, OWNER_ID)).thenReturn(Optional.of(current));
        when(projectRepository.updateDetails(
                eq(PROJECT_ID), eq(OWNER_ID), eq(2L), eq("Старое имя"), isNull(), eq(NOW)
        )).thenReturn(0);

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.update(OWNER_ID, PROJECT_ID, new UpdateProjectRequest(null, null, 2L)));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_VERSION_CONFLICT", exception.getCode());
    }

    @Test
    void deleteRejectsStaleVersion() {
        when(projectRepository.deleteOwned(PROJECT_ID, OWNER_ID, 1L)).thenReturn(0);
        when(projectRepository.existsByIdAndOwnerId(PROJECT_ID, OWNER_ID)).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.delete(OWNER_ID, PROJECT_ID, 1L));

        assertEquals(409, exception.getStatus().value());
        assertEquals("PROJECT_VERSION_CONFLICT", exception.getCode());
    }

    @Test
    void deleteHidesForeignProjectAsNotFound() {
        when(projectRepository.deleteOwned(PROJECT_ID, OWNER_ID, 0L)).thenReturn(0);
        when(projectRepository.existsByIdAndOwnerId(PROJECT_ID, OWNER_ID)).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.delete(OWNER_ID, PROJECT_ID, 0L));

        assertEquals(404, exception.getStatus().value());
        assertEquals("PROJECT_NOT_FOUND", exception.getCode());
    }

    @Test
    void deleteRejectsNegativeVersion() {
        ApiException exception = assertThrows(ApiException.class,
                () -> projectService.delete(OWNER_ID, PROJECT_ID, -1L));

        assertEquals(400, exception.getStatus().value());
        assertEquals("VALIDATION_FAILED", exception.getCode());
        verify(projectRepository, never()).deleteOwned(any(), any(), anyLong());
    }

    @Test
    void deleteSucceedsWhenConditionalDeleteAffectsRow() {
        when(projectRepository.deleteOwned(PROJECT_ID, OWNER_ID, 3L)).thenReturn(1);

        projectService.delete(OWNER_ID, PROJECT_ID, 3L);

        verify(projectRepository).deleteOwned(PROJECT_ID, OWNER_ID, 3L);
        assertTrue(true);
    }

    private static User owner() {
        User user = new User("student1", "hash", NOW);
        ReflectionTestUtils.setField(user, "id", OWNER_ID);
        return user;
    }

    private static Project project(Long id, String name, String description, long version) {
        Project project = new Project(owner(), name, description, NOW);
        ReflectionTestUtils.setField(project, "id", id);
        ReflectionTestUtils.setField(project, "version", version);
        return project;
    }
}
