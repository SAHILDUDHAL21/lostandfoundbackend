package com.sahil.lostandfound.config;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Server-side guard for mutating endpoints.
 *
 * Previously the JWT was never checked outside /api/auth/*, so ANY anonymous user
 * could delete/edit any item, claim or comment (ownership was enforced only in the
 * browser). This guard makes ownership checks real on the server.
 */
@Component
public class AuthGuard {

    private final JwtUtil jwtUtil;

    public AuthGuard(JwtUtil jwtUtil) {
        this.jwtUtil = jwtUtil;
    }

    /**
     * Requires a valid Bearer token and returns the authenticated user's email.
     * Throws 401 when no token or an invalid/expired token is supplied.
     */
    public String requireEmail(String authHeader) {
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            String email = jwtUtil.extractValidEmail(authHeader.substring(7));
            if (email != null) return email;
        }
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Login required. Please sign in again.");
    }

    /** Returns authenticated email or null when no header/token is present (no exception). */
    public String optionalEmail(String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) return null;
        return jwtUtil.extractValidEmail(authHeader.substring(7));
    }

    /**
     * Blocks the action when the record belongs to a different user.
     * Records created before emails were recorded (ownerEmail == null) are
     * grandfathered so existing demo/legacy data keeps working.
     */
    public void requireOwnership(String actorEmail, String ownerEmail, String actionDescription) {
        if (ownerEmail == null || ownerEmail.isBlank()) return; // legacy record without owner email
        if (!ownerEmail.equalsIgnoreCase(actorEmail)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Only the original author can " + actionDescription + " this.");
        }
    }
}
