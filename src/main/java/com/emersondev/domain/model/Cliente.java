package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class Cliente {

  private UUID id;
  private String name;
  private String phone;
  private String email;
  private String address;
  private BigDecimal totalPurchases;
  private LocalDateTime lastPurchaseDate;
  private String tier; // nuevo, silver, gold
  private List<String> preferences;
  private LocalDateTime createdAt;

  public Cliente() {}

  // Reglas de negocio — actualizar tier automáticamente
  public void actualizarTier() {
    if (this.totalPurchases == null) {
      this.tier = "nuevo";
      return;
    }
    if (this.totalPurchases.compareTo(new BigDecimal("1000")) >= 0) {
      this.tier = "gold";
    } else if (this.totalPurchases.compareTo(new BigDecimal("300")) >= 0) {
      this.tier = "silver";
    } else {
      this.tier = "nuevo";
    }
  }

  // Regla de negocio — registrar una compra
  public void registrarCompra(BigDecimal monto) {
    if (this.totalPurchases == null) {
      this.totalPurchases = BigDecimal.ZERO;
    }
    this.totalPurchases = this.totalPurchases.add(monto);
    this.lastPurchaseDate = LocalDateTime.now();
    this.actualizarTier();
  }

  public boolean esGold() { return "gold".equals(this.tier); }
  public boolean esSilver() { return "silver".equals(this.tier); }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public String getName() { return name; }
  public void setName(String name) { this.name = name; }

  public String getPhone() { return phone; }
  public void setPhone(String phone) { this.phone = phone; }

  public String getEmail() { return email; }
  public void setEmail(String email) { this.email = email; }

  public String getAddress() { return address; }
  public void setAddress(String address) { this.address = address; }

  public BigDecimal getTotalPurchases() { return totalPurchases; }
  public void setTotalPurchases(BigDecimal t) { this.totalPurchases = t; }

  public LocalDateTime getLastPurchaseDate() { return lastPurchaseDate; }
  public void setLastPurchaseDate(LocalDateTime l) {
    this.lastPurchaseDate = l; }

  public String getTier() { return tier; }
  public void setTier(String tier) { this.tier = tier; }

  public List<String> getPreferences() { return preferences; }
  public void setPreferences(List<String> preferences) {
    this.preferences = preferences; }

  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) {
    this.createdAt = createdAt; }

  // Regla de negocio — actualizar perfil con datos nuevos (solo si no son nulos)
  public void actualizarPerfil(Cliente datosNuevos) {
    if (datosNuevos.getName() != null) this.name = datosNuevos.getName();
    if (datosNuevos.getPhone() != null) this.phone = datosNuevos.getPhone();
    if (datosNuevos.getEmail() != null) this.email = datosNuevos.getEmail();
    if (datosNuevos.getAddress() != null) this.address = datosNuevos.getAddress();
    if (datosNuevos.getPreferences() != null) this.preferences = datosNuevos.getPreferences();
  }
}