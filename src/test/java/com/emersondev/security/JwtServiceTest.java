package com.emersondev.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JwtService — Generacion y validacion de tokens")
class JwtServiceTest {

  private static final String VALID_SECRET = "test-secret-key-at-least-32-bytes-long-2026";

  @Test
  @DisplayName("Genera y valida un token HS256 con secreto UTF-8 valido")
  void generateAndValidateToken_withUtf8Secret() {
    JwtService jwtService = new JwtService(VALID_SECRET, 60_000L);
    UserDetails user = User.withUsername("admin@denraf.pe")
            .password("encoded")
            .authorities("ROLE_ADMIN")
            .build();

    String token = jwtService.generateToken(user, "ADMIN");
    Claims claims = jwtService.parseClaims(token);

    assertThat(jwtService.getExpiration()).isEqualTo(60_000L);
    assertThat(claims.getSubject()).isEqualTo("admin@denraf.pe");
    assertThat(jwtService.extractRol(token)).isEqualTo("ADMIN");
    assertThat(jwtService.isTokenValid(claims, user)).isTrue();
  }

  @Test
  @DisplayName("Soporta secretos codificados en Base64 con prefijo base64:")
  void generateAndValidateToken_withBase64Secret() {
    String base64 = Base64.getEncoder()
            .encodeToString(VALID_SECRET.getBytes(StandardCharsets.UTF_8));
    JwtService jwtService = new JwtService("base64:" + base64, 60_000L);
    UserDetails user = User.withUsername("vendor@denraf.pe")
            .password("encoded")
            .authorities("ROLE_VENDOR")
            .build();

    String token = jwtService.generateToken(user, "VENDOR");

    assertThat(jwtService.isTokenValid(token, user)).isTrue();
  }

  @Test
  @DisplayName("Rechaza secretos cortos menores a 32 bytes o vacios al inicializar")
  void constructor_rejectsWeakOrBlankSecret() {
    assertThatThrownBy(() -> new JwtService("   ", 60_000L))
            .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new JwtService("demasiado-corto", 60_000L))
            .isInstanceOf(IllegalStateException.class);
    assertThatThrownBy(() -> new JwtService(VALID_SECRET, 0L))
            .isInstanceOf(IllegalStateException.class);
  }

  @Test
  @DisplayName("Rechaza token si el usuario fue inhabilitado")
  void isTokenValid_returnsFalseForDisabledUser() {
    JwtService jwtService = new JwtService(VALID_SECRET, 60_000L);
    UserDetails activeUser = User.withUsername("vendor@denraf.pe")
            .password("encoded")
            .authorities("ROLE_VENDOR")
            .build();
    UserDetails disabledUser = User.withUsername("vendor@denraf.pe")
            .password("encoded")
            .authorities("ROLE_VENDOR")
            .disabled(true)
            .build();

    String token = jwtService.generateToken(activeUser, "VENDOR");

    assertThat(jwtService.isTokenValid(token, disabledUser)).isFalse();
  }

  @Test
  @DisplayName("Rechaza tokens expirados y tokens firmados con otra clave")
  void parseClaims_rejectsExpiredAndTamperedTokens() {
    JwtService expiringService = new JwtService(VALID_SECRET, 1L);
    JwtService otherKeyService = new JwtService("other-secret-key-at-least-32-bytes-long-9999", 60_000L);
    UserDetails user = User.withUsername("vendor@denraf.pe")
            .password("encoded")
            .authorities("ROLE_VENDOR")
            .build();

    String expiredToken = expiringService.generateToken(user, "VENDOR");
    String foreignToken = otherKeyService.generateToken(user, "VENDOR");

    assertThatThrownBy(() -> {
      Thread.sleep(10L);
      expiringService.parseClaims(expiredToken);
    }).isInstanceOf(ExpiredJwtException.class);

    assertThatThrownBy(() -> expiringService.parseClaims(foreignToken))
            .isInstanceOf(SignatureException.class);
  }
}
