package com.emersondev.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

@Service
public class JwtService {

  private static final String BASE64_PREFIX = "base64:";
  private static final int MIN_KEY_BYTES = 32;

  private final SecretKey signingKey;
  private final long expiration;

  public JwtService(
          @Value("${jwt.secret}") String secret,
          @Value("${jwt.expiration}") long expiration) {
    if (secret == null || secret.isBlank()) {
      throw new IllegalStateException("La propiedad jwt.secret es obligatoria");
    }
    byte[] keyBytes = resolveKeyBytes(secret);
    if (keyBytes.length < MIN_KEY_BYTES) {
      throw new IllegalStateException(
              "La propiedad jwt.secret debe tener al menos 32 bytes (256 bits)");
    }
    if (expiration <= 0) {
      throw new IllegalStateException("La propiedad jwt.expiration debe ser mayor a 0");
    }
    this.signingKey = Keys.hmacShaKeyFor(keyBytes);
    this.expiration = expiration;
  }

  public String generateToken(UserDetails userDetails, String rol) {
    Map<String, Object> claims = new HashMap<>();
    claims.put("rol", rol);

    long now = System.currentTimeMillis();
    return Jwts.builder()
            .claims(claims)
            .subject(userDetails.getUsername())
            .issuedAt(new Date(now))
            .expiration(new Date(now + expiration))
            .signWith(signingKey, Jwts.SIG.HS256)
            .compact();
  }

  public long getExpiration() {
    return expiration;
  }

  public Claims parseClaims(String token) {
    return Jwts.parser()
            .verifyWith(signingKey)
            .build()
            .parseSignedClaims(token)
            .getPayload();
  }

  public String extractEmail(String token) {
    return extractClaim(token, Claims::getSubject);
  }

  public String extractRol(String token) {
    return extractClaim(token, claims -> claims.get("rol", String.class));
  }

  public boolean isTokenValid(String token, UserDetails userDetails) {
    Claims claims = parseClaims(token);
    return isTokenValid(claims, userDetails);
  }

  public boolean isTokenValid(Claims claims, UserDetails userDetails) {
    if (claims == null || userDetails == null) {
      return false;
    }
    String email = claims.getSubject();
    Date exp = claims.getExpiration();
    return email != null
            && email.equals(userDetails.getUsername())
            && exp != null
            && !exp.before(new Date())
            && userDetails.isEnabled()
            && userDetails.isAccountNonLocked()
            && userDetails.isAccountNonExpired()
            && userDetails.isCredentialsNonExpired();
  }

  private <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
    return claimsResolver.apply(parseClaims(token));
  }

  private byte[] resolveKeyBytes(String secret) {
    if (secret.startsWith(BASE64_PREFIX)) {
      return Decoders.BASE64.decode(secret.substring(BASE64_PREFIX.length()).trim());
    }
    return secret.getBytes(StandardCharsets.UTF_8);
  }
}
