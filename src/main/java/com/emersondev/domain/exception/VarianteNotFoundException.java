package com.emersondev.domain.exception;

public class VarianteNotFoundException extends RuntimeException {

  public VarianteNotFoundException(String id) {
    super("Variante no encontrada con id: " + id);
  }
}
