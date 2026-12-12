package com.ailearning.tracker.learningservice.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

@Component
public class JwtUserResolver {

    @Value("${app.jwtSecret:ailearningtrackersecretkeykeykeykeykeykeykeykeykeykeykeykey}")
    private String jwtSecret;

    public JwtUserResolver() {
    }

    public JwtUserResolver(String jwtSecret) {
        this.jwtSecret = jwtSecret;
    }

    private Key signingKey() {
        return Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
    }

    public Optional<AuthenticatedUser> resolveOptional(HttpServletRequest request, Long requestedUserId) {
        String header = request.getHeader("Authorization");
        if (header == null || !header.startsWith("Bearer ")) {
            return Optional.empty();
        }
        String token = header.substring(7).trim();
        if (token.isEmpty()) {
            return Optional.empty();
        }
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(signingKey())
                    .build()
                    .parseClaimsJws(token)
                    .getBody();

            Long tokenUserId = extractLongClaim(claims.get("userId"));
            if (tokenUserId != null && requestedUserId != null && !tokenUserId.equals(requestedUserId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "Access denied: cannot access another user's learning records.");
            }
            Long effectiveUserId = tokenUserId != null ? tokenUserId : requestedUserId;
            if (effectiveUserId == null || effectiveUserId <= 0) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated userId missing.");
            }

            List<String> roles = extractRoles(claims.get("roles"));
            return Optional.of(new AuthenticatedUser(effectiveUserId, claims.getSubject(), roles));
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired authentication token.");
        }
    }

    public AuthenticatedUser requireAuthenticatedUser(HttpServletRequest request, Long requestedUserId) {
        return resolveOptional(request, requestedUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Authentication required."));
    }

    private Long extractLongClaim(Object raw) {
        if (raw instanceof Number num) {
            return num.longValue();
        }
        if (raw instanceof String s && !s.isBlank()) {
            return Long.parseLong(s);
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private List<String> extractRoles(Object raw) {
        if (raw instanceof List<?> list) {
            return list.stream().map(Object::toString).toList();
        }
        return Collections.emptyList();
    }
}
