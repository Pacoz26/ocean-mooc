package com.oceanmooc.backend.security;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;

import javax.crypto.SecretKey;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    /** Upper bound for JWT lifetime: 30 days in milliseconds. */
    public static final long MAX_EXPIRATION_MILLIS = 30L * 24 * 60 * 60 * 1000;

    private final SecretKey signingKey;
    private final long expiration;
    private final Clock clock;

    @Autowired
    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.expiration}") long expiration
    ) {
        this(secret, expiration, Clock.systemUTC());
    }

    public JwtService(String secret, long expiration, Clock clock) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "JWT secret configuration is missing or blank"
            );
        }
        try {
            this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        } catch (WeakKeyException exception) {
            // Do not expose the secret or its length in the failure message/cause.
            throw new IllegalStateException(
                    "JWT secret configuration does not satisfy the minimum key size"
            );
        }
        if (expiration <= 0 || expiration > MAX_EXPIRATION_MILLIS) {
            throw new IllegalStateException(
                    "JWT expiration configuration must be positive and within the allowed maximum"
            );
        }
        this.expiration = expiration;
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public String generateToken(UserDetails userDetails, Long userId, String role) {
        Instant now = clock.instant();
        long expiresAtMillis = Math.addExact(now.toEpochMilli(), expiration);
        return Jwts.builder()
                .subject(userDetails.getUsername())
                .claim("userId", userId)
                .claim("username", userDetails.getUsername())
                .claim("role", role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(Instant.ofEpochMilli(expiresAtMillis)))
                .signWith(signingKey)
                .compact();
    }

    public String extractUsername(String token) {
        Claims claims = claims(token);
        String username = claims.get("username", String.class);
        return username != null ? username : claims.getSubject();
    }

    public Long extractUserId(String token) {
        Number userId = claims(token).get("userId", Number.class);
        return userId.longValue();
    }

    public String extractRole(String token) {
        return claims(token).get("role", String.class);
    }

    /**
     * A token is only valid while the subject matches, is unexpired, and the account
     * is still enabled. The enabled check runs against freshly loaded user state on
     * every request, so disabling an account invalidates already-issued tokens.
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            Claims claims = claims(token);
            return claims.getSubject().equals(userDetails.getUsername())
                    && claims.getExpiration().after(Date.from(clock.instant()))
                    && userDetails.isEnabled();
        } catch (JwtException | IllegalArgumentException exception) {
            return false;
        }
    }

    private Claims claims(String token) {
        return Jwts.parser()
                .verifyWith(signingKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
