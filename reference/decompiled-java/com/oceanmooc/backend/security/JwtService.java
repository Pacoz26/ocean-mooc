package com.oceanmooc.backend.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.Date;
import java.util.Objects;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

@Service
public class JwtService {
   public static final long MAX_EXPIRATION_MILLIS = 2592000000L;
   private final SecretKey signingKey;
   private final long expiration;
   private final Clock clock;

   @Autowired
   public JwtService(@Value("${app.jwt.secret}") String secret, @Value("${app.jwt.expiration}") long expiration) {
      this(secret, expiration, Clock.systemUTC());
   }

   public JwtService(String secret, long expiration, Clock clock) {
      if (secret != null && !secret.isBlank()) {
         try {
            this.signingKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
         } catch (WeakKeyException var6) {
            throw new IllegalStateException("JWT secret configuration does not satisfy the minimum key size");
         }

         if (expiration > 0L && expiration <= 2592000000L) {
            this.expiration = expiration;
            this.clock = (Clock)Objects.requireNonNull(clock, "clock");
         } else {
            throw new IllegalStateException("JWT expiration configuration must be positive and within the allowed maximum");
         }
      } else {
         throw new IllegalStateException("JWT secret configuration is missing or blank");
      }
   }

   public String generateToken(UserDetails userDetails, Long userId, String role) {
      Instant now = this.clock.instant();
      long expiresAtMillis = Math.addExact(now.toEpochMilli(), this.expiration);
      return Jwts.builder().subject(userDetails.getUsername()).claim("userId", userId).claim("username", userDetails.getUsername()).claim("role", role).issuedAt(Date.from(now)).expiration(Date.from(Instant.ofEpochMilli(expiresAtMillis))).signWith(this.signingKey).compact();
   }

   public String extractUsername(String token) {
      Claims claims = this.claims(token);
      String username = (String)claims.get("username", String.class);
      return username != null ? username : claims.getSubject();
   }

   public Long extractUserId(String token) {
      Number userId = (Number)this.claims(token).get("userId", Number.class);
      return userId.longValue();
   }

   public String extractRole(String token) {
      return (String)this.claims(token).get("role", String.class);
   }

   public boolean isTokenValid(String token, UserDetails userDetails) {
      try {
         Claims claims = this.claims(token);
         return claims.getSubject().equals(userDetails.getUsername()) && claims.getExpiration().after(Date.from(this.clock.instant())) && userDetails.isEnabled();
      } catch (IllegalArgumentException | JwtException var4) {
         return false;
      }
   }

   private Claims claims(String token) {
      return (Claims)Jwts.parser().verifyWith(this.signingKey).build().parseSignedClaims(token).getPayload();
   }
}
