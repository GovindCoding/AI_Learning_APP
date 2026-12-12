package com.ailearning.tracker.learningservice.security;

import java.util.List;

public record AuthenticatedUser(
        Long userId,
        String username,
        List<String> roles
) {
    public boolean isAdmin() {
        return roles != null && roles.stream()
                .anyMatch(r -> "ROLE_ADMIN".equalsIgnoreCase(r) || "ADMIN".equalsIgnoreCase(r));
    }
}
