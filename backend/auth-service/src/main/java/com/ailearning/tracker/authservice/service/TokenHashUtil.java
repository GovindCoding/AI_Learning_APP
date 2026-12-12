package com.ailearning.tracker.authservice.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;

final class TokenHashUtil {
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private TokenHashUtil() {}

    static String generateSixDigitCode() {
        return String.format("%06d", SECURE_RANDOM.nextInt(1_000_000));
    }

    static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    static boolean constantTimeHashEquals(String expectedHash, String rawCode) {
        byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
        byte[] actual = sha256(rawCode).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, actual);
    }
}
