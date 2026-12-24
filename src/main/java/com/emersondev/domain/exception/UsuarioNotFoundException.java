package com.emersondev.domain.exception;

public class UsuarioNotFoundException extends RuntimeException {

  public UsuarioNotFoundException(String identifier) {
    super("Usuario no encontrado: " + identifier);
  }
}
