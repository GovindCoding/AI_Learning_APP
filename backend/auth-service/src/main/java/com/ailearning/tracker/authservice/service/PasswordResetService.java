package com.ailearning.tracker.authservice.service;

import com.ailearning.tracker.authservice.config.PasswordPolicy;
import com.ailearning.tracker.authservice.model.PasswordResetToken;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.repository.PasswordResetTokenRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class PasswordResetService {

    private static final int MAX_VERIFICATION_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final EmailVerificationService emailService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.passwordReset.expirationMinutes:15}")
    private int expirationMinutes;

    @Value("${app.passwordReset.devPreviewCode:true}")
    private boolean devPreviewCodeEnabled;

    public PasswordResetService(
            UserRepository userRepository,
            PasswordResetTokenRepository tokenRepository,
            EmailVerificationService emailService,
            PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
        this.passwordEncoder = passwordEncoder;
    }

    public record ResetInitiationResult(boolean emailDispatched, String devPreviewCode) {}

    @Transactional
    public ResetInitiationResult initiateReset(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);
        if (userOpt.isEmpty()) {
            // Avoid leaking whether an email address is registered
            return new ResetInitiationResult(false, null);
        }

        User user = userOpt.get();
        if (Boolean.FALSE.equals(user.getEnabled())) {
            return new ResetInitiationResult(false, null);
        }

        tokenRepository.invalidateActiveTokensByEmail(user.getEmail());

        String code = TokenHashUtil.generateSixDigitCode();
        PasswordResetToken resetToken = PasswordResetToken.builder()
                .user(user)
                .email(user.getEmail())
                .codeHash(TokenHashUtil.sha256(code))
                .expiresAt(LocalDateTime.now().plusMinutes(expirationMinutes))
                .used(false)
                .attempts(0)
                .build();
        tokenRepository.save(resetToken);

        boolean dispatched = emailService.sendPasswordResetEmail(user.getEmail(), user.getUsername(), code);
        String preview = (!dispatched && devPreviewCodeEnabled) ? code : null;
        return new ResetInitiationResult(dispatched, preview);
    }

    @Transactional
    public Optional<String> verifyCode(String rawEmail, String rawCode) {
        Optional<PasswordResetToken> tokenOpt = findValidToken(rawEmail, rawCode);
        return tokenOpt.isPresent()
                ? Optional.empty()
                : Optional.of("Invalid or expired verification code.");
    }

    @Transactional
    public Optional<String> resetPassword(String rawEmail, String rawCode, String newPassword) {
        Optional<String> policyError = PasswordPolicy.validate(newPassword);
        if (policyError.isPresent()) {
            return policyError;
        }

        Optional<PasswordResetToken> tokenOpt = findValidToken(rawEmail, rawCode);
        if (tokenOpt.isEmpty()) {
            return Optional.of("Invalid or expired verification code.");
        }

        PasswordResetToken token = tokenOpt.get();
        User user = token.getUser();
        user.setPassword(passwordEncoder.encode(newPassword));
        userRepository.save(user);

        token.setUsed(true);
        tokenRepository.save(token);
        return Optional.empty();
    }

    private Optional<PasswordResetToken> findValidToken(String rawEmail, String rawCode) {
        String email = rawEmail == null ? "" : rawEmail.trim();
        String code = rawCode == null ? "" : rawCode.trim();
        if (email.isEmpty() || !code.matches("\\d{6}")) {
            return Optional.empty();
        }

        Optional<PasswordResetToken> tokenOpt =
                tokenRepository.findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(email);
        if (tokenOpt.isEmpty()) {
            return Optional.empty();
        }

        PasswordResetToken token = tokenOpt.get();
        if (token.getExpiresAt().isBefore(LocalDateTime.now()) || token.getAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
            token.setUsed(true);
            tokenRepository.save(token);
            return Optional.empty();
        }

        if (!TokenHashUtil.constantTimeHashEquals(token.getCodeHash(), code)) {
            token.setAttempts(token.getAttempts() + 1);
            if (token.getAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
                token.setUsed(true);
            }
            tokenRepository.save(token);
            return Optional.empty();
        }

        return Optional.of(token);
    }
}
