package com.emersondev.domain.model;

import java.util.Locale;

public enum CategoriaGasto {
  RENT("rent", "Alquiler"),
  UTILITIES("utilities", "Servicios"),
  SUPPLIES("supplies", "Insumos"),
  SALARY("salary", "Salario"),
  OTHER("other", "Otros");

  private final String code;
  private final String label;

  CategoriaGasto(String code, String label) {
    this.code = code;
    this.label = label;
  }

  public String getCode() {
    return code;
  }

  public String getLabel() {
    return label;
  }

  public static CategoriaGasto fromCode(String code) {
    if (code == null || code.isBlank()) {
      return OTHER;
    }
    String normalized = code.trim().toLowerCase(Locale.ROOT);
    for (CategoriaGasto categoria : values()) {
      if (categoria.code.equals(normalized)) {
        return categoria;
      }
    }
    return OTHER;
  }
}
