package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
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
  private Long version;
  private LocalDateTime createdAt;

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

  public void registrarCompra(BigDecimal monto) {
    if (monto == null || monto.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("El monto de la compra no puede ser nulo ni negativo");
    }
    if (this.totalPurchases == null) {
      this.totalPurchases = BigDecimal.ZERO;
    }
    this.totalPurchases = this.totalPurchases.add(monto);
    this.lastPurchaseDate = LocalDateTime.now();
    this.actualizarTier();
  }

  public void revertirCompra(BigDecimal monto) {
    if (monto == null || monto.compareTo(BigDecimal.ZERO) <= 0) {
      return;
    }
    if (this.totalPurchases == null) {
      this.totalPurchases = BigDecimal.ZERO;
    }
    BigDecimal nuevoTotal = this.totalPurchases.subtract(monto);
    this.totalPurchases = nuevoTotal.compareTo(BigDecimal.ZERO) < 0
            ? BigDecimal.ZERO
            : nuevoTotal;
    this.actualizarTier();
  }

  public void actualizarPerfil(Cliente datosNuevos) {
    if (datosNuevos.getName() != null) this.name = datosNuevos.getName();
    if (datosNuevos.getPhone() != null) this.phone = datosNuevos.getPhone();
    if (datosNuevos.getEmail() != null) this.email = datosNuevos.getEmail();
    if (datosNuevos.getAddress() != null) this.address = datosNuevos.getAddress();
    if (datosNuevos.getPreferences() != null) this.preferences = datosNuevos.getPreferences();
  }

  public boolean esGold() {
    return "gold".equals(this.tier);
  }

  public boolean esSilver() {
    return "silver".equals(this.tier);
  }
}
