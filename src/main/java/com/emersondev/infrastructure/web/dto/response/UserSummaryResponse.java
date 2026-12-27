package com.emersondev.infrastructure.web.dto.response;

import java.time.LocalDateTime;

public record UserSummaryResponse(
        String id,
        String nombre,
        String email,
        String rol,
        boolean activo,
        LocalDateTime createdAt
) {
  public UserSummaryResponse(String id, String nombre, String email, String rol) {
    this(id, nombre, email, rol, true, null);
  }
}
