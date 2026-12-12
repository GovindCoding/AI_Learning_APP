package com.ailearning.tracker.authservice.controller;

import com.ailearning.tracker.authservice.config.PasswordPolicy;
import com.ailearning.tracker.authservice.model.Role;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.payload.AdminUserRequest;
import com.ailearning.tracker.authservice.payload.MessageResponse;
import com.ailearning.tracker.authservice.repository.RoleRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Administrative user management endpoints restricted to ROLE_ADMIN.
 */
@RestController
@RequestMapping("/api/v1/admin/users")
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @GetMapping
    public ResponseEntity<List<User>> listAllUsers() {
        return ResponseEntity.ok(userRepository.findAll(Sort.by(Sort.Direction.ASC, "id")));
    }

    @PostMapping
    public ResponseEntity<?> createUser(@RequestBody AdminUserRequest request) {
        if (request.getUsername() == null || request.getUsername().isBlank() ||
            request.getEmail() == null || request.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Username and email are required."));
        }
        if (userRepository.existsByUsername(request.getUsername().trim())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Username is already taken."));
        }
        if (userRepository.existsByEmail(request.getEmail().trim())) {
            return ResponseEntity.badRequest().body(new MessageResponse("Email is already in use."));
        }

        Optional<String> policyError = PasswordPolicy.validate(request.getPassword());
        if (policyError.isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse(policyError.get()));
        }

        Set<Role> resolvedRoles = resolveRoles(request.getRoles());
        User user = User.builder()
                .username(request.getUsername().trim())
                .email(request.getEmail().trim())
                .password(passwordEncoder.encode(request.getPassword()))
                .level(request.getLevel() != null ? request.getLevel() : 1)
                .xp(request.getXp() != null ? request.getXp() : 0)
                .streak(0)
                .currentStreak(0)
                .maxStreak(0)
                .onboardingDone(request.getOnboardingDone() != null ? request.getOnboardingDone() : true)
                .enabled(request.getEnabled() != null ? request.getEnabled() : true)
                .emailVerified(true)
                .roles(resolvedRoles)
                .build();

        User saved = userRepository.save(user);
        return ResponseEntity.ok(saved);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> updateUser(@PathVariable Long id, @RequestBody AdminUserRequest request) {
        Optional<User> existingOpt = userRepository.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        User user = existingOpt.get();
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        boolean isSelf = user.getUsername().equalsIgnoreCase(currentUsername);

        if (request.getUsername() != null && !request.getUsername().isBlank()) {
            String nextUsername = request.getUsername().trim();
            if (!nextUsername.equals(user.getUsername()) && userRepository.existsByUsername(nextUsername)) {
                return ResponseEntity.badRequest().body(new MessageResponse("Username is already taken."));
            }
            user.setUsername(nextUsername);
        }

        if (request.getEmail() != null && !request.getEmail().isBlank()) {
            String nextEmail = request.getEmail().trim();
            if (!nextEmail.equals(user.getEmail()) && userRepository.existsByEmail(nextEmail)) {
                return ResponseEntity.badRequest().body(new MessageResponse("Email is already in use."));
            }
            user.setEmail(nextEmail);
        }

        if (request.getRoles() != null && !request.getRoles().isEmpty()) {
            Set<Role> resolvedRoles = resolveRoles(request.getRoles());
            boolean keepsAdmin = resolvedRoles.stream().anyMatch(r -> "ROLE_ADMIN".equals(r.getName()));
            if (isSelf && !keepsAdmin) {
                return ResponseEntity.badRequest().body(new MessageResponse("You cannot remove your own Admin role."));
            }
            user.setRoles(resolvedRoles);
        }

        if (request.getEnabled() != null) {
            if (isSelf && !request.getEnabled()) {
                return ResponseEntity.badRequest().body(new MessageResponse("You cannot disable your own account."));
            }
            user.setEnabled(request.getEnabled());
        }

        if (request.getPassword() != null && !request.getPassword().isBlank()) {
            Optional<String> policyError = PasswordPolicy.validate(request.getPassword());
            if (policyError.isPresent()) {
                return ResponseEntity.badRequest().body(new MessageResponse(policyError.get()));
            }
            user.setPassword(passwordEncoder.encode(request.getPassword()));
        }

        return ResponseEntity.ok(userRepository.save(user));
    }

    @PatchMapping("/{id}/password")
    public ResponseEntity<?> resetPassword(@PathVariable Long id, @RequestBody Map<String, String> payload) {
        Optional<User> existingOpt = userRepository.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        String newPassword = payload.get("password");
        Optional<String> policyError = PasswordPolicy.validate(newPassword);
        if (policyError.isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse(policyError.get()));
        }

        User user = existingOpt.get();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);
        return ResponseEntity.ok(new MessageResponse("Password updated successfully."));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<?> toggleStatus(@PathVariable Long id, @RequestBody Map<String, Boolean> payload) {
        Optional<User> existingOpt = userRepository.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        User user = existingOpt.get();
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        Boolean enabled = payload.getOrDefault("enabled", !Boolean.TRUE.equals(user.getEnabled()));

        if (user.getUsername().equalsIgnoreCase(currentUsername) && !enabled) {
            return ResponseEntity.badRequest().body(new MessageResponse("You cannot disable your own account."));
        }

        user.setEnabled(enabled);
        return ResponseEntity.ok(userRepository.save(user));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> deleteUser(@PathVariable Long id) {
        Optional<User> existingOpt = userRepository.findById(id);
        if (existingOpt.isEmpty()) {
            return ResponseEntity.notFound().build();
        }

        User user = existingOpt.get();
        String currentUsername = SecurityContextHolder.getContext().getAuthentication().getName();
        if (user.getUsername().equalsIgnoreCase(currentUsername)) {
            return ResponseEntity.badRequest().body(new MessageResponse("You cannot delete your own account."));
        }

        userRepository.delete(user);
        return ResponseEntity.ok(new MessageResponse("User deleted successfully."));
    }

    private Set<Role> resolveRoles(Set<String> rawRoles) {
        Set<Role> roles = new HashSet<>();
        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_USER").build()));

        if (rawRoles == null || rawRoles.isEmpty()) {
            roles.add(userRole);
            return roles;
        }

        for (String roleStr : rawRoles) {
            String normalized = roleStr.trim().toUpperCase();
            if ("ADMIN".equals(normalized) || "ROLE_ADMIN".equals(normalized)) {
                Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                        .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_ADMIN").build()));
                roles.add(adminRole);
                roles.add(userRole);
            } else {
                roles.add(userRole);
            }
        }
        return roles;
    }
}
