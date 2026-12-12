package com.ailearning.tracker.authservice.service;

import com.ailearning.tracker.authservice.model.EmailVerificationToken;
import com.ailearning.tracker.authservice.model.User;
import com.ailearning.tracker.authservice.repository.EmailVerificationTokenRepository;
import com.ailearning.tracker.authservice.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class SignupVerificationService {

    private static final int MAX_VERIFICATION_ATTEMPTS = 5;

    private final UserRepository userRepository;
    private final EmailVerificationTokenRepository tokenRepository;
    private final EmailVerificationService emailService;

    @Value("${app.passwordReset.expirationMinutes:15}")
    private int expirationMinutes;

    @Value("${app.passwordReset.devPreviewCode:true}")
    private boolean devPreviewCodeEnabled;

    public SignupVerificationService(
            UserRepository userRepository,
            EmailVerificationTokenRepository tokenRepository,
            EmailVerificationService emailService) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.emailService = emailService;
    }

    public record VerificationDispatchResult(boolean emailDispatched, String devPreviewCode) {}

    @Transactional
    public VerificationDispatchResult issueVerificationCode(User user) {
        tokenRepository.invalidateActiveTokensByEmail(user.getEmail());

        String code = TokenHashUtil.generateSixDigitCode();
        EmailVerificationToken token = EmailVerificationToken.builder()
                .user(user)
                .email(user.getEmail())
                .codeHash(TokenHashUtil.sha256(code))
                .expiresAt(LocalDateTime.now().plusMinutes(expirationMinutes))
                .used(false)
                .attempts(0)
                .build();
        tokenRepository.save(token);

        boolean dispatched = emailService.sendSignupVerificationEmail(user.getEmail(), user.getUsername(), code);
        String preview = (!dispatched && devPreviewCodeEnabled) ? code : null;
        return new VerificationDispatchResult(dispatched, preview);
    }

    @Transactional
    public VerificationDispatchResult resendVerification(String rawEmail) {
        String email = rawEmail == null ? "" : rawEmail.trim();
        Optional<User> userOpt = userRepository.findByEmailIgnoreCase(email);
        if (userOpt.isEmpty() || Boolean.TRUE.equals(userOpt.get().getEmailVerified())) {
            return new VerificationDispatchResult(false, null);
        }
        return issueVerificationCode(userOpt.get());
    }

    @Transactional
    public Optional<String> verifyEmail(String rawEmail, String rawCode) {
        String email = rawEmail == null ? "" : rawEmail.trim();
        String code = rawCode == null ? "" : rawCode.trim();
        if (email.isEmpty() || !code.matches("\\d{6}")) {
            return Optional.of("Please enter a valid 6-digit verification code.");
        }

        Optional<EmailVerificationToken> tokenOpt =
                tokenRepository.findTopByEmailIgnoreCaseAndUsedFalseOrderByCreatedAtDesc(email);
        if (tokenOpt.isEmpty()) {
            return Optional.of("Invalid or expired verification code.");
        }

        EmailVerificationToken token = tokenOpt.get();
        if (token.getExpiresAt().isBefore(LocalDateTime.now()) || token.getAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
            token.setUsed(true);
            tokenRepository.save(token);
            return Optional.of("Verification code has expired. Please request a new code.");
        }

        if (!TokenHashUtil.constantTimeHashEquals(token.getCodeHash(), code)) {
            token.setAttempts(token.getAttempts() + 1);
            if (token.getAttempts() >= MAX_VERIFICATION_ATTEMPTS) {
                token.setUsed(true);
            }
            tokenRepository.save(token);
            return Optional.of("Invalid verification code.");
        }

        token.setUsed(true);
        tokenRepository.save(token);

        User user = token.getUser();
        user.setEmailVerified(true);
        userRepository.save(user);
        return Optional.empty();
    }
}
