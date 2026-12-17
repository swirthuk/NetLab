package com.netlab.backend.auth.domain;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.netlab.backend.common.web.ApiException;
import org.junit.jupiter.api.Test;

class CredentialsPolicyTest {

    @Test
    void normalizesUsernameByTrimmingAndLowercasing() {
        assertEquals("student_1", UsernamePolicy.normalize("  Student_1  "));
        assertEquals("", UsernamePolicy.normalize(null));
    }

    @Test
    void acceptsValidNormalizedUsername() {
        assertDoesNotThrow(() -> UsernamePolicy.validateNormalized("student_1"));
        assertDoesNotThrow(() -> UsernamePolicy.validateNormalized("a.b-c"));
        assertDoesNotThrow(() -> UsernamePolicy.validateNormalized("abc"));
    }

    @Test
    void rejectsTooShortOrInvalidUsername() {
        assertBadRequest(() -> UsernamePolicy.validateNormalized("ab"));
        assertBadRequest(() -> UsernamePolicy.validateNormalized("student one"));
        assertBadRequest(() -> UsernamePolicy.validateNormalized("студент"));
        assertBadRequest(() -> UsernamePolicy.validateNormalized("a".repeat(51)));
    }

    @Test
    void acceptsPasswordLengthFromTenToSeventyTwoCharacters() {
        assertDoesNotThrow(() -> PasswordPolicy.validate("a".repeat(10)));
        assertDoesNotThrow(() -> PasswordPolicy.validate("a".repeat(72)));
    }

    @Test
    void rejectsPasswordOutsideAllowedLength() {
        assertBadRequest(() -> PasswordPolicy.validate("short"));
        assertBadRequest(() -> PasswordPolicy.validate("a".repeat(9)));
        assertBadRequest(() -> PasswordPolicy.validate("a".repeat(73)));
        assertBadRequest(() -> PasswordPolicy.validate("           "));
        assertBadRequest(() -> PasswordPolicy.validate(null));
    }

    private static void assertBadRequest(Runnable action) {
        ApiException exception = assertThrows(ApiException.class, action::run);
        assertEquals(400, exception.getStatus().value());
        assertEquals("VALIDATION_FAILED", exception.getCode());
    }
}
