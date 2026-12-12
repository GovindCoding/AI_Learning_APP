package com.ailearning.tracker.authservice.config;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Enforces the application password policy:
 * minimum 8 characters, at least 1 uppercase letter, 1 lowercase letter, and 1 special character.
 */
public final class PasswordPolicy {
    private static final int MIN_LENGTH = 8;
    private static final Pattern UPPERCASE = Pattern.compile("[A-Z]");
    private static final Pattern LOWERCASE = Pattern.compile("[a-z]");
    private static final Pattern SPECIAL = Pattern.compile("[^A-Za-z0-9\\s]");

    private PasswordPolicy() {}

    public static Optional<String> validate(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return Optional.of("Password must be at least 8 characters long.");
        }
        if (!UPPERCASE.matcher(password).find()) {
            return Optional.of("Password must contain at least 1 uppercase letter (A-Z).");
        }
        if (!LOWERCASE.matcher(password).find()) {
            return Optional.of("Password must contain at least 1 lowercase letter (a-z).");
        }
        if (!SPECIAL.matcher(password).find()) {
            return Optional.of("Password must contain at least 1 special character (e.g., !@#$%^&*).");
        }
        return Optional.empty();
    }
}
