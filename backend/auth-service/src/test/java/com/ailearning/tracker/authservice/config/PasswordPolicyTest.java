package com.ailearning.tracker.authservice.config;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PasswordPolicyTest {

    @Test
    void rejectsTooShortPassword() {
        assertTrue(PasswordPolicy.validate("Aa1!xyz").isPresent());
    }

    @Test
    void rejectsMissingUppercase() {
        assertTrue(PasswordPolicy.validate("aa1!abcd").isPresent());
    }

    @Test
    void rejectsMissingLowercase() {
        assertTrue(PasswordPolicy.validate("AA1!ABCD").isPresent());
    }

    @Test
    void rejectsMissingSpecialCharacter() {
        assertTrue(PasswordPolicy.validate("Aa123456").isPresent());
    }

    @Test
    void acceptsValidStrongPassword() {
        assertTrue(PasswordPolicy.validate("Admin@1234").isEmpty());
        assertTrue(PasswordPolicy.validate("User#2026").isEmpty());
    }
}
