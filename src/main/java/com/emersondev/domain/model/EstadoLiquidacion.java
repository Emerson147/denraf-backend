package com.emersondev.domain.model;

public enum EstadoLiquidacion {
  ACTIVO,
  LENTO,
  CONGELADO;

  public static EstadoLiquidacion desdeFerias(int feriasSinVender) {
    if (feriasSinVender < 4) {
      return ACTIVO;
    }
    if (feriasSinVender <= 8) {
      return LENTO;
    }
    return CONGELADO;
  }
}
