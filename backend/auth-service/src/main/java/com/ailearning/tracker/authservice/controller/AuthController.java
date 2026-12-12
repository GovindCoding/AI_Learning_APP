package com.ailearning.tracker.authservice.controller;

import com.ailearning.tracker.authservice.config.JwtUtils;
import com.ailearning.tracker.authservice.config.PasswordPolicy;
import com.ailearning.tracker.authservice.config.UserDetailsImpl;
import com.ailearning.tracker.authservice.model.InterestCategory;
import com.ailearning.tracker.authservice.model.Role;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.model.UserInterest;
import com.ailearning.tracker.authservice.payload.*;
import com.ailearning.tracker.authservice.repository.InterestCategoryRepository;
import com.ailearning.tracker.authservice.repository.RoleRepository;
import com.ailearning.tracker.authservice.repository.UserInterestRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import com.ailearning.tracker.authservice.service.PasswordResetService;
import com.ailearning.tracker.authservice.service.SignupVerificationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@CrossOrigin(origins = "*", maxAge = 3600)
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    @Autowired
    AuthenticationManager authenticationManager;

    @Autowired
    UserRepository userRepository;

    @Autowired
    RoleRepository roleRepository;

    @Autowired
    PasswordEncoder encoder;

    @Autowired
    JwtUtils jwtUtils;

    @Autowired
    PasswordResetService passwordResetService;

    @Autowired
    SignupVerificationService signupVerificationService;

    @Autowired
    InterestCategoryRepository interestCategoryRepository;

    @Autowired
    UserInterestRepository userInterestRepository;

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

    @PostMapping("/login")
    public ResponseEntity<?> authenticateUser(@RequestBody LoginRequest loginRequest) {
        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(loginRequest.getUsername(), loginRequest.getPassword()));

            SecurityContextHolder.getContext().setAuthentication(authentication);
            String jwt = jwtUtils.generateJwtToken(authentication);

            UserDetailsImpl userDetails = (UserDetailsImpl) authentication.getPrincipal();
            User dbUser = userRepository.findByUsername(userDetails.getUsername()).orElse(null);
            if (dbUser != null && Boolean.FALSE.equals(dbUser.getEmailVerified())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of(
                        "message", "Please verify your email address before signing in.",
                        "emailNotVerified", true,
                        "email", dbUser.getEmail()
                ));
            }

            List<String> roles = userDetails.getAuthorities().stream()
                    .map(item -> item.getAuthority())
                    .collect(Collectors.toList());

            return ResponseEntity.ok(new JwtResponse(jwt,
                    userDetails.getId(),
                    userDetails.getUsername(),
                    userDetails.getEmail(),
                    roles,
                    dbUser != null ? Boolean.TRUE.equals(dbUser.getOnboardingDone()) : true));
        } catch (DisabledException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(new MessageResponse("Account is disabled. Contact an administrator."));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(new MessageResponse("Invalid username or password."));
        }
    }

    @PostMapping({"/signup", "/register"})
    @Transactional(rollbackFor = Exception.class)
    public ResponseEntity<?> registerUser(@RequestBody SignupRequest signUpRequest) {
        String firstName = signUpRequest.getFirstName() != null ? signUpRequest.getFirstName().trim() : "";
        String lastName = signUpRequest.getLastName() != null ? signUpRequest.getLastName().trim() : "";
        String email = signUpRequest.getEmail() != null ? signUpRequest.getEmail().trim() : "";

        if (firstName.isEmpty() || lastName.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: First name and last name are required."));
        }
        if (email.isEmpty() || !EMAIL_PATTERN.matcher(email).matches()) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: Please provide a valid email address."));
        }
        if (userRepository.findByEmailIgnoreCase(email).isPresent() || userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: Email is already in use!"));
        }

        Optional<String> policyError = PasswordPolicy.validate(signUpRequest.getPassword());
        if (policyError.isPresent()) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: " + policyError.get()));
        }

        if (signUpRequest.getConfirmPassword() == null
                || !signUpRequest.getConfirmPassword().equals(signUpRequest.getPassword())) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: Password and confirm password do not match."));
        }

        boolean hasIds = signUpRequest.getInterestIds() != null && !signUpRequest.getInterestIds().isEmpty();
        boolean hasNames = signUpRequest.getInterestNames() != null && !signUpRequest.getInterestNames().isEmpty();
        if (!hasIds && !hasNames) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: Please select at least one AI learning interest."));
        }

        List<InterestCategory> selectedInterests = new java.util.ArrayList<>();
        if (hasIds) {
            Set<Long> uniqueInterestIds = new LinkedHashSet<>(signUpRequest.getInterestIds());
            interestCategoryRepository.findAllById(uniqueInterestIds).stream()
                    .filter(c -> Boolean.TRUE.equals(c.getActive()))
                    .forEach(selectedInterests::add);
        }
        if (selectedInterests.isEmpty() && hasNames) {
            for (String rawName : signUpRequest.getInterestNames()) {
                if (rawName != null && !rawName.isBlank()) {
                    interestCategoryRepository.findByNameIgnoreCase(rawName.trim())
                            .filter(c -> Boolean.TRUE.equals(c.getActive()))
                            .ifPresent(selectedInterests::add);
                }
            }
        }
        if (selectedInterests.isEmpty()) {
            return ResponseEntity.badRequest()
                    .body(new MessageResponse("Error: Selected learning interests are invalid or inactive."));
        }

        String resolvedUsername = resolveUniqueUsername(signUpRequest.getUsername(), firstName, lastName, email);

        // Create new user's account (requires email verification before login)
        User user = User.builder()
                .username(resolvedUsername)
                .firstName(firstName)
                .lastName(lastName)
                .email(email)
                .password(encoder.encode(signUpRequest.getPassword()))
                .level(1)
                .xp(0)
                .streak(0)
                .currentStreak(0)
                .maxStreak(0)
                .onboardingDone(false)
                .enabled(true)
                .emailVerified(false)
                .build();

        // Public signup always assigns standard ROLE_USER; Admin roles are managed by Admins
        Set<Role> roles = new HashSet<>();
        Role userRole = roleRepository.findByName("ROLE_USER")
                .orElseGet(() -> roleRepository.save(Role.builder().name("ROLE_USER").build()));
        roles.add(userRole);

        user.setRoles(roles);
        User savedUser = userRepository.save(user);

        for (InterestCategory category : selectedInterests) {
            userInterestRepository.save(UserInterest.builder()
                    .user(savedUser)
                    .interestCategory(category)
                    .build());
        }

        SignupVerificationService.VerificationDispatchResult dispatch =
                signupVerificationService.issueVerificationCode(savedUser);

        Map<String, Object> response = new HashMap<>();
        response.put("message", "Account created! Enter the 6-digit verification code sent to your email.");
        response.put("requiresEmailVerification", true);
        response.put("email", savedUser.getEmail());
        response.put("username", savedUser.getUsername());
        response.put("emailDispatched", dispatch.emailDispatched());
        if (dispatch.devPreviewCode() != null) {
            response.put("devPreviewCode", dispatch.devPreviewCode());
        }
        return ResponseEntity.ok(response);
    }

    private String resolveUniqueUsername(String requestedUsername, String firstName, String lastName, String email) {
        String base = (requestedUsername != null && !requestedUsername.isBlank())
                ? requestedUsername.trim()
                : (firstName + "." + lastName).toLowerCase().replaceAll("[^a-z0-9._-]", "");
        base = base.replaceAll("^[._-]+|[._-]+$", "");
        if (base.isBlank()) {
            base = email.split("@")[0].replaceAll("[^a-zA-Z0-9._-]", "").replaceAll("^[._-]+|[._-]+$", "");
        }
        if (base.isBlank()) {
            base = "learner";
        }
        if (base.length() > 42) {
            base = base.substring(0, 42);
        }
        String candidate = base;
        int suffix = 1;
        while (userRepository.existsByUsername(candidate)) {
            candidate = base + suffix;
            suffix++;
        }
        return candidate;
    }

    @PostMapping("/verify-email")
    public ResponseEntity<?> verifyEmail(@RequestBody VerifyResetCodeRequest request) {
        Optional<String> error = signupVerificationService.verifyEmail(request.getEmail(), request.getCode());
        if (error.isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse(error.get()));
        }
        return ResponseEntity.ok(Map.of(
                "verified", true,
                "message", "Email verified successfully! You can now sign in."
        ));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<?> resendVerification(@RequestBody ForgotPasswordRequest request) {
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Email address is required."));
        }
        SignupVerificationService.VerificationDispatchResult dispatch =
                signupVerificationService.resendVerification(request.getEmail());

        Map<String, Object> response = new HashMap<>();
        response.put("message", "If that account is awaiting verification, a new 6-digit code has been sent.");
        response.put("emailDispatched", dispatch.emailDispatched());
        if (dispatch.devPreviewCode() != null) {
            response.put("devPreviewCode", dispatch.devPreviewCode());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody ForgotPasswordRequest request) {
        if (request.getEmail() == null || request.getEmail().isBlank()) {
            return ResponseEntity.badRequest().body(new MessageResponse("Email address is required."));
        }

        PasswordResetService.ResetInitiationResult result = passwordResetService.initiateReset(request.getEmail());
        Map<String, Object> response = new HashMap<>();
        response.put("message", "If an account with that email exists, a 6-digit verification code has been sent.");
        response.put("emailDispatched", result.emailDispatched());
        if (result.devPreviewCode() != null) {
            response.put("devPreviewCode", result.devPreviewCode());
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/verify-reset-code")
    public ResponseEntity<?> verifyResetCode(@RequestBody VerifyResetCodeRequest request) {
        Optional<String> error = passwordResetService.verifyCode(request.getEmail(), request.getCode());
        if (error.isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse(error.get()));
        }
        return ResponseEntity.ok(Map.of(
                "valid", true,
                "message", "Verification code confirmed. You may now set a new password."
        ));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest request) {
        Optional<String> error = passwordResetService.resetPassword(
                request.getEmail(),
                request.getCode(),
                request.getNewPassword()
        );
        if (error.isPresent()) {
            return ResponseEntity.badRequest().body(new MessageResponse(error.get()));
        }
        return ResponseEntity.ok(new MessageResponse("Password reset successfully. You can now sign in."));
    }
}
