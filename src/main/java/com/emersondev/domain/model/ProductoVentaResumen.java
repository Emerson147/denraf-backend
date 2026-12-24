package com.emersondev.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

public record ProductoVentaResumen(
        UUID productId,
        LocalDateTime ultimaVenta,
        Long unidadesUltimos30Dias
) {
  public ProductoVentaResumen {
    if (unidadesUltimos30Dias == null) {
      unidadesUltimos30Dias = 0L;
    }
  }
}
