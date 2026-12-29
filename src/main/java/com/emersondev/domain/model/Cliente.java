package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Cliente {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  public static final BigDecimal UMBRAL_VIP = new BigDecimal("2000");
  public static final BigDecimal UMBRAL_RECURRENTE = new BigDecimal("500");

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
    if (this.totalPurchases.compareTo(UMBRAL_VIP) >= 0) {
      this.tier = "gold";
    } else if (this.totalPurchases.compareTo(UMBRAL_RECURRENTE) >= 0) {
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
    this.lastPurchaseDate = LocalDateTime.now(ZONA_PERU);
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
    if (this.totalPurchases.compareTo(BigDecimal.ZERO) == 0) {
      this.lastPurchaseDate = null;
    }
    this.actualizarTier();
  }

  public void normalizarCampos() {
    if (this.name != null) {
      this.name = this.name.trim();
    }
    this.phone = limpiarTextoOpcional(this.phone);
    this.email = limpiarTextoOpcional(this.email);
    this.address = limpiarTextoOpcional(this.address);
    if (this.preferences == null) {
      this.preferences = List.of();
    }
  }

  public void actualizarPerfil(Cliente datosNuevos) {
    if (datosNuevos.getName() != null && !datosNuevos.getName().isBlank()) {
      this.name = datosNuevos.getName().trim();
    }
    this.phone = limpiarTextoOpcional(datosNuevos.getPhone());
    this.email = limpiarTextoOpcional(datosNuevos.getEmail());
    this.address = limpiarTextoOpcional(datosNuevos.getAddress());
    this.preferences = datosNuevos.getPreferences() != null ? datosNuevos.getPreferences() : List.of();
  }

  public static String normalizarTelefonoClave(String rawPhone) {
    if (rawPhone == null || rawPhone.isBlank()) {
      return null;
    }
    String digits = rawPhone.replaceAll("[^0-9]", "");
    if (digits.length() == 11 && digits.startsWith("519")) {
      return digits.substring(2);
    }
    return digits.length() >= 7 ? digits : null;
  }

  private static String limpiarTextoOpcional(String valor) {
    if (valor == null) {
      return null;
    }
    String limpio = valor.trim();
    return limpio.isEmpty() ? null : limpio;
  }

  public boolean esGold() {
    return "gold".equals(this.tier);
  }

  public boolean esSilver() {
    return "silver".equals(this.tier);
  }
}
