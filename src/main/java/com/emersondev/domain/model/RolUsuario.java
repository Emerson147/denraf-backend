package com.emersondev.domain.model;

import java.util.Locale;
import java.util.Optional;

public enum RolUsuario {
  ADMIN,
  VENDOR;

  public String authority() {
    return "ROLE_" + name();
  }

  public static Optional<RolUsuario> fromString(String value) {
    if (value == null || value.isBlank()) {
      return Optional.empty();
    }
    try {
      return Optional.of(RolUsuario.valueOf(value.trim().toUpperCase(Locale.ROOT)));
    } catch (IllegalArgumentException ex) {
      return Optional.empty();
    }
  }
}
