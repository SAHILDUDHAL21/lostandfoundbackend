package com.sahil.lostandfound.config;

import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Central password hashing. Previously passwords were stored and compared as
 * plain text ("user.getPassword().equals(loginRequest.getPassword())").
 */
@Component
public class PasswordService {

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public String encode(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    /**
     * Verifies a raw password against either a BCrypt hash or a legacy plaintext row.
     */
    public boolean matches(String rawPassword, String storedPassword) {
        if (rawPassword == null || storedPassword == null || storedPassword.isBlank()) return false;
        if (isHashed(storedPassword)) {
            return encoder.matches(rawPassword, storedPassword);
        }
        // Legacy plaintext row (pre-migration data): constant-time comparison
        return MessageDigest.isEqual(
                storedPassword.getBytes(StandardCharsets.UTF_8),
                rawPassword.getBytes(StandardCharsets.UTF_8));
    }

    public boolean isHashed(String storedPassword) {
        return storedPassword != null && storedPassword.startsWith("$2");
    }
}
