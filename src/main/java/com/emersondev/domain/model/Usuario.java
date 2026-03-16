package com.emersondev.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class Usuario {

  private UUID id;
  private String nombre;
  private String email;
  private String password;
  private String rol; // ADMIN o VENDOR
  private boolean activo;
  private LocalDateTime createdAt;

  public Usuario() {}

  // Regla de negocio
  public boolean esAdmin() {
    return "ADMIN".equals(this.rol);
  }

  public boolean esVendedor() {
    return "VENDOR".equals(this.rol);
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public String getNombre() { return nombre; }
  public void setNombre(String nombre) { this.nombre = nombre; }

  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = email; }

  public String getPassword() { return password; }
  public void setPassword(String password) { this.password = password; }

  public String getRol() { return rol; }
  public void setRol(String rol) { this.rol = rol; }

  public boolean isActivo() { return activo; }
  public void setActivo(boolean activo) { this.activo = activo; }

  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime c) { this.createdAt = c; }
}
