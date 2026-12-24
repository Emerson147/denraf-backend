package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Venta {

  private static final BigDecimal IGV_DEFECTO = new BigDecimal("18");

  private UUID id;
  private String saleNumber;
  private UUID userId;
  private UUID vendedorId;
  private UUID customerId;
  private List<VentaItem> items;
  private BigDecimal subtotal;
  private BigDecimal discount;
  private BigDecimal tax;
  private BigDecimal total;
  private String paymentMethod;
  private String status;
  private String notes;
  private String createdBy;
  private Long version;
  private LocalDateTime createdAt;

  public void calcularSubtotal() {
    if (items == null || items.isEmpty()) {
      this.subtotal = BigDecimal.ZERO;
      return;
    }
    this.subtotal = items.stream()
            .map(VentaItem::getSubtotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
  }

  public void calcularTotal() {
    calcularTotal(IGV_DEFECTO);
  }

  public void calcularTotal(BigDecimal taxPercent) {
    BigDecimal baseSubtotal = this.subtotal != null ? this.subtotal : BigDecimal.ZERO;
    BigDecimal descuento = this.discount != null ? this.discount : BigDecimal.ZERO;

    if (descuento.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("El descuento no puede ser negativo");
    }
    if (descuento.compareTo(baseSubtotal) > 0) {
      throw new IllegalArgumentException("El descuento no puede superar el subtotal de la venta");
    }

    this.discount = descuento.setScale(2, RoundingMode.HALF_UP);
    this.total = baseSubtotal.subtract(descuento).setScale(2, RoundingMode.HALF_UP);

    BigDecimal porcentajeIgv = (taxPercent != null && taxPercent.compareTo(BigDecimal.ZERO) >= 0)
            ? taxPercent
            : IGV_DEFECTO;

    if (porcentajeIgv.compareTo(BigDecimal.ZERO) == 0) {
      this.tax = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
      return;
    }

    // Los precios de catalogo incluyen IGV: baseImponible = total / (1 + igv/100)
    BigDecimal divisorIgv = BigDecimal.ONE.add(
            porcentajeIgv.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));
    BigDecimal baseImponible = this.total.divide(divisorIgv, 2, RoundingMode.HALF_UP);
    this.tax = this.total.subtract(baseImponible).setScale(2, RoundingMode.HALF_UP);
  }

  public boolean estaCompletada() {
    return "completed".equals(this.status);
  }

  public boolean sePuedeCancelar() {
    return "pending".equals(this.status) || "completed".equals(this.status);
  }
}
