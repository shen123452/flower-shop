package com.flower.shop.util;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class PasswordUtils {

    private static final BCryptPasswordEncoder ENCODER = new BCryptPasswordEncoder();

    private PasswordUtils() {
    }

    public static boolean matches(String rawPassword, String hashedPassword) {
        if (rawPassword == null || hashedPassword == null || hashedPassword.isBlank()) {
            return false;
        }
        if (isBcryptHash(hashedPassword)) {
            return ENCODER.matches(rawPassword, hashedPassword);
        }
        return sha256(rawPassword).equalsIgnoreCase(hashedPassword);
    }

    public static String hash(String rawPassword) {
        return ENCODER.encode(rawPassword);
    }

    public static boolean needsRehash(String hashedPassword) {
        return !isBcryptHash(hashedPassword);
    }

    public static String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder builder = new StringBuilder(hashed.length * 2);
            for (byte item : hashed) {
                builder.append(String.format("%02x", item));
            }
            return builder.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("System does not support SHA-256", e);
        }
    }

    private static boolean isBcryptHash(String hashedPassword) {
        return hashedPassword.startsWith("$2a$")
                || hashedPassword.startsWith("$2b$")
                || hashedPassword.startsWith("$2y$");
    }
}
