package com.ailearning.tracker.authservice.service;

import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Sends verification emails for account signup and password reset via configured SMTP (e.g. Amazon SES / Gmail).
 * Falls back to structured server logging when SMTP is disabled in local/dev environments.
 */
@Service
public class EmailVerificationService {

    private static final Logger logger = LoggerFactory.getLogger(EmailVerificationService.class);

    private final ObjectProvider<JavaMailSender> mailSenderProvider;

    @Value("${app.mail.enabled:false}")
    private boolean mailEnabled;

    @Value("${spring.mail.host:}")
    private String mailHost;

    @Value("${app.mail.from:no-reply@ai-learning.example.com}")
    private String fromAddress;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @Value("${app.passwordReset.expirationMinutes:15}")
    private int expirationMinutes;

    @Value("${app.passwordReset.devPreviewCode:true}")
    private boolean devPreviewCodeEnabled;

    public EmailVerificationService(ObjectProvider<JavaMailSender> mailSenderProvider) {
        this.mailSenderProvider = mailSenderProvider;
    }

    public boolean sendPasswordResetEmail(String recipientEmail, String username, String verificationCode) {
        String encodedEmail = URLEncoder.encode(recipientEmail, StandardCharsets.UTF_8);
        String baseUrl = frontendUrl != null ? frontendUrl : "http://localhost:5173";
        String resetLink = String.format("%s/forgot-password?email=%s&code=%s",
                baseUrl.replaceAll("/+$", ""), encodedEmail, verificationCode);

        return sendVerificationEmail(
                recipientEmail,
                username,
                verificationCode,
                "AI Learning Tracker - Password Reset Verification Code",
                "Password Reset Verification",
                "Use the 6-digit verification code below to reset your AI Learning Tracker password.",
                resetLink,
                "Reset Password"
        );
    }

    public boolean sendSignupVerificationEmail(String recipientEmail, String username, String verificationCode) {
        String baseUrl = frontendUrl != null ? frontendUrl : "http://localhost:5173";
        String verifyLink = baseUrl.replaceAll("/+$", "");
        return sendVerificationEmail(
                recipientEmail,
                username,
                verificationCode,
                "AI Learning Tracker - Verify Your Email Address",
                "Verify Your Email Address",
                "Welcome to AI Learning Tracker! Enter the 6-digit verification code below to activate your account.",
                verifyLink,
                "Open AI Learning Tracker"
        );
    }

    private boolean sendVerificationEmail(
            String recipientEmail,
            String username,
            String verificationCode,
            String subject,
            String heading,
            String introText,
            String actionUrl,
            String actionLabel) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (!mailEnabled || !StringUtils.hasText(mailHost) || mailSender == null) {
            logger.info("[DEV EMAIL FALLBACK] {} for {} ({}): code={}, link={}",
                    heading, username, recipientEmail, verificationCode, actionUrl);
            return false;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(fromAddress);
            helper.setTo(recipientEmail);
            helper.setSubject(subject);

            String htmlBody = """
                <div style="font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:24px;background:#0f172a;color:#e2e8f0;border-radius:12px;">
                  <h2 style="color:#22d3ee;margin-top:0;">%s</h2>
                  <p>Hi <strong>%s</strong>,</p>
                  <p>%s This code expires in <strong>%d minutes</strong>.</p>
                  <div style="margin:24px 0;padding:16px;text-align:center;background:#1e293b;border:1px solid #334155;border-radius:10px;font-size:28px;font-weight:bold;letter-spacing:8px;color:#38bdf8;">
                    %s
                  </div>
                  <a href="%s" style="display:inline-block;padding:12px 20px;background:#06b6d4;color:#ffffff;text-decoration:none;border-radius:8px;font-weight:bold;">
                    %s
                  </a>
                  <p style="margin-top:24px;font-size:12px;color:#94a3b8;">If you did not initiate this request, you can safely ignore this email.</p>
                </div>
                """.formatted(
                    escapeHtml(heading),
                    escapeHtml(username),
                    escapeHtml(introText),
                    expirationMinutes,
                    verificationCode,
                    actionUrl,
                    escapeHtml(actionLabel)
                );

            helper.setText(htmlBody, true);
            mailSender.send(message);
            logger.info("Sent '{}' email to {}", subject, recipientEmail);
            return true;
        } catch (Exception ex) {
            logger.error("Failed to send '{}' email to {}: {}", subject, recipientEmail, ex.getMessage());
            if (devPreviewCodeEnabled) {
                logger.info("[DEV FALLBACK AFTER SMTP FAILURE] {} for {} ({}): code={}",
                        heading, username, recipientEmail, verificationCode);
                return false;
            }
            throw new IllegalStateException("Unable to deliver verification email. Check SMTP configuration.", ex);
        }
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }
}
