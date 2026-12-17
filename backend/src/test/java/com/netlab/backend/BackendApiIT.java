package com.netlab.backend;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.netlab.backend.auth.domain.User;
import com.netlab.backend.auth.persistence.UserRepository;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("integration")
class BackendApiIT {

    private static final String PASSWORD = "correct-horse-battery";
    private static final String XSRF_COOKIE = "XSRF-TOKEN";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void healthReportsDatabaseState() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.database").value("UP"));
    }

    @Test
    void unauthenticatedRequestsReceiveProblemJson401() throws Exception {
        expectProblem(get("/api/auth/me"), 401, "UNAUTHORIZED");
        expectProblem(get("/api/projects"), 401, "UNAUTHORIZED");
    }

    @Test
    void registerLoginMeAndLogoutFlow() throws Exception {
        String suffix = suffix();
        String rawUsername = "Student_IT_" + suffix;
        String username = rawUsername.toLowerCase(Locale.ROOT);
        CsrfBundle csrf = fetchCsrf();

        mockMvc.perform(withCsrf(post("/api/auth/register"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "  " + rawUsername + "  ", "password", PASSWORD))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value(username));

        expectProblem(withCsrf(post("/api/auth/register"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", rawUsername, "password", PASSWORD))),
                409, "USERNAME_TAKEN");

        expectProblem(withCsrf(post("/api/auth/login"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", username, "password", "wrong-password-123"))),
                401, "INVALID_CREDENTIALS");

        expectProblem(withCsrf(post("/api/auth/login"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "missing_" + suffix, "password", PASSWORD))),
                401, "INVALID_CREDENTIALS");

        User stored = userRepository.findByUsername(username).orElseThrow();
        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertFalse(stored.getPasswordHash().contains(PASSWORD));
        assertTrue(stored.getPasswordHash().startsWith("$2"));
        assertTrue(passwordEncoder.matches(PASSWORD, stored.getPasswordHash()));

        MockHttpSession previousSession = new MockHttpSession();
        MvcResult login = mockMvc.perform(withCsrf(post("/api/auth/login"), csrf)
                        .session(previousSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", rawUsername, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        assertTrue(previousSession.isInvalid());
        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        assertNotEquals(previousSession.getId(), session.getId());

        mockMvc.perform(get("/api/auth/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value(username));

        mockMvc.perform(withCsrf(post("/api/auth/logout"), csrf).session(session))
                .andExpect(status().isNoContent());
        assertTrue(session.isInvalid());

        expectProblem(get("/api/auth/me"), 401, "UNAUTHORIZED");
    }

    @Test
    void csrfCookieIsReadableByScriptAndUnsafeRequestsRequireHeader() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(XSRF_COOKIE))
                .andExpect(cookie().httpOnly(XSRF_COOKIE, false))
                .andExpect(jsonPath("$.headerName").value("X-XSRF-TOKEN"))
                .andExpect(jsonPath("$.token").isNotEmpty());

        expectProblem(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "csrf_user", "password", PASSWORD))),
                403, "CSRF_INVALID");

        expectProblem(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "csrf_user", "password", PASSWORD))),
                403, "CSRF_INVALID");

        SessionContext context = registerAndLogin(unique("csrf_"));
        expectProblem(post("/api/projects")
                        .session(context.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Без CSRF"))),
                403, "CSRF_INVALID");
    }

    @Test
    void projectLifecycleIsolationAndVersionConflicts() throws Exception {
        SessionContext alice = registerAndLogin(unique("alice_"));
        String projectName = "Сеть кампуса " + suffix();

        MvcResult created = mockMvc.perform(withCsrf(post("/api/projects"), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "  " + projectName + "  ", "description", "Учебный проект"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(projectName))
                .andExpect(jsonPath("$.description").value("Учебный проект"))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.createdAt").isNotEmpty())
                .andExpect(jsonPath("$.updatedAt").isNotEmpty())
                .andReturn();
        long projectId = numberAt(created, "$.id");

        expectProblem(withCsrf(post("/api/projects"), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", projectName))),
                409, "PROJECT_NAME_TAKEN");

        mockMvc.perform(get("/api/projects").session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(projectId))
                .andExpect(jsonPath("$[0].name").value(projectName));

        mockMvc.perform(get("/api/projects/{id}", projectId).session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(projectName));

        MvcResult updated = mockMvc.perform(withCsrf(patch("/api/projects/{id}", projectId), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Лаборатория 1", "description", "", "expectedVersion", 0))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Лаборатория 1"))
                .andExpect(jsonPath("$.description").doesNotExist())
                .andExpect(jsonPath("$.version").value(1))
                .andReturn();
        assertTrue(updated.getResponse().getContentAsString(StandardCharsets.UTF_8).contains("\"version\":1"));

        expectProblem(withCsrf(patch("/api/projects/{id}", projectId), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Устаревшее имя", "expectedVersion", 0))),
                409, "PROJECT_VERSION_CONFLICT");

        mockMvc.perform(get("/api/projects/{id}", projectId).session(alice.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Лаборатория 1"))
                .andExpect(jsonPath("$.version").value(1));

        MvcResult secondCreated = mockMvc.perform(withCsrf(post("/api/projects"), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Второй проект"))))
                .andExpect(status().isCreated())
                .andReturn();
        long secondProjectId = numberAt(secondCreated, "$.id");

        expectProblem(withCsrf(patch("/api/projects/{id}", projectId), alice.csrf())
                        .session(alice.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Второй проект", "expectedVersion", 1))),
                409, "PROJECT_NAME_TAKEN");

        SessionContext bob = registerAndLogin(unique("bob_"));
        mockMvc.perform(get("/api/projects").session(bob.session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        expectProblem(get("/api/projects/{id}", projectId).session(bob.session()), 404, "PROJECT_NOT_FOUND");
        expectProblem(withCsrf(patch("/api/projects/{id}", projectId), bob.csrf())
                        .session(bob.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Чужой проект", "expectedVersion", 1))),
                404, "PROJECT_NOT_FOUND");
        expectProblem(withCsrf(delete("/api/projects/{id}", projectId).param("expectedVersion", "1"), bob.csrf())
                        .session(bob.session()),
                404, "PROJECT_NOT_FOUND");

        expectProblem(withCsrf(delete("/api/projects/{id}", projectId).param("expectedVersion", "0"), alice.csrf())
                        .session(alice.session()),
                409, "PROJECT_VERSION_CONFLICT");

        mockMvc.perform(withCsrf(delete("/api/projects/{id}", projectId).param("expectedVersion", "1"), alice.csrf())
                        .session(alice.session()))
                .andExpect(status().isNoContent());

        expectProblem(get("/api/projects/{id}", projectId).session(alice.session()), 404, "PROJECT_NOT_FOUND");

        mockMvc.perform(withCsrf(delete("/api/projects/{id}", secondProjectId).param("expectedVersion", "0"), alice.csrf())
                        .session(alice.session()))
                .andExpect(status().isNoContent());
    }

    @Test
    void validationErrorsUseProblemDetailsWithFields() throws Exception {
        CsrfBundle csrf = fetchCsrf();

        mockMvc.perform(withCsrf(post("/api/auth/register"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", "a!", "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        SessionContext context = registerAndLogin(unique("valid_"));
        mockMvc.perform(withCsrf(post("/api/projects"), context.csrf())
                        .session(context.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "   "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.name").isNotEmpty());

        MvcResult created = mockMvc.perform(withCsrf(post("/api/projects"), context.csrf())
                        .session(context.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("name", "Проект"))))
                .andExpect(status().isCreated())
                .andReturn();
        long projectId = numberAt(created, "$.id");

        mockMvc.perform(withCsrf(patch("/api/projects/{id}", projectId), context.csrf())
                        .session(context.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Новое имя\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.expectedVersion").isNotEmpty());

        mockMvc.perform(withCsrf(patch("/api/projects/{id}", projectId), context.csrf())
                        .session(context.session())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("expectedVersion", -1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.expectedVersion").isNotEmpty());

        expectProblem(withCsrf(delete("/api/projects/{id}", projectId), context.csrf())
                        .session(context.session()),
                400, "INVALID_REQUEST");

        expectProblem(withCsrf(delete("/api/projects/{id}", projectId).param("expectedVersion", "-1"), context.csrf())
                        .session(context.session()),
                400, "VALIDATION_FAILED");
    }

    private CsrfBundle fetchCsrf() throws Exception {
        MvcResult result = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(cookie().exists(XSRF_COOKIE))
                .andReturn();
        Cookie csrfCookie = result.getResponse().getCookie(XSRF_COOKIE);
        assertNotNull(csrfCookie);
        String body = result.getResponse().getContentAsString();
        String headerName = JsonPath.read(body, "$.headerName");
        String token = JsonPath.read(body, "$.token");
        return new CsrfBundle(headerName, token, csrfCookie);
    }

    private SessionContext registerAndLogin(String rawUsername) throws Exception {
        CsrfBundle csrf = fetchCsrf();
        String username = rawUsername.toLowerCase(Locale.ROOT);

        mockMvc.perform(withCsrf(post("/api/auth/register"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", rawUsername, "password", PASSWORD))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username));

        MvcResult login = mockMvc.perform(withCsrf(post("/api/auth/login"), csrf)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("username", rawUsername, "password", PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn();

        MockHttpSession session = (MockHttpSession) login.getRequest().getSession(false);
        assertNotNull(session);
        return new SessionContext(session, csrf, username);
    }

    private MockHttpServletRequestBuilder withCsrf(MockHttpServletRequestBuilder builder, CsrfBundle csrf) {
        return builder.cookie(csrf.cookie()).header(csrf.headerName(), csrf.token());
    }

    private MvcResult expectProblem(MockHttpServletRequestBuilder builder, int status, String code) throws Exception {
        MvcResult result = mockMvc.perform(builder)
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.type").value("urn:netlab:error:" + code.toLowerCase(Locale.ROOT).replace('_', '-')))
                .andExpect(jsonPath("$.title").isNotEmpty())
                .andExpect(jsonPath("$.detail").isNotEmpty())
                .andExpect(jsonPath("$.traceId").isNotEmpty())
                .andExpect(jsonPath("$.stackTrace").doesNotExist())
                .andExpect(jsonPath("$.trace").doesNotExist())
                .andReturn();

        String body = result.getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertFalse(body.contains("org.springframework"));
        assertFalse(body.contains("java.lang."));
        return result;
    }

    private String json(Object value) {
        return objectMapper.writeValueAsString(value);
    }

    private static long numberAt(MvcResult result, String path) throws Exception {
        Number value = JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
        return value.longValue();
    }

    private static String suffix() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private static String unique(String prefix) {
        return prefix + suffix();
    }

    private record CsrfBundle(String headerName, String token, Cookie cookie) {
    }

    private record SessionContext(MockHttpSession session, CsrfBundle csrf, String username) {
    }
}
