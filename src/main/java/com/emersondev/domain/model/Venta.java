package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class Venta {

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
  private LocalDateTime createdAt;

  public Venta() {}

  // Regla de negocio 1 — calcular subtotal desde los items
  public void calcularSubtotal() {
    if (items == null || items.isEmpty()) {
      this.subtotal = BigDecimal.ZERO;
      return;
    }
    this.subtotal = items.stream()
            .map(VentaItem::getSubtotal)
            .reduce(BigDecimal.ZERO, BigDecimal::add);
  }

  // Regla de negocio 2 — calcular total con IGV y descuento
  public void calcularTotal() {
    BigDecimal descuento = this.discount != null
            ? this.discount : BigDecimal.ZERO;
    BigDecimal impuesto = this.tax != null
            ? this.tax : BigDecimal.ZERO;

    this.total = this.subtotal
            .subtract(descuento)
            .add(impuesto);
  }

  // Regla de negocio 3 — verificar si está completada
  public boolean estaCompletada() {
    return "completed".equals(this.status);
  }

  // Regla de negocio 4 — verificar si se puede cancelar
  public boolean sePuedeCancelar() {
    return "pending".equals(this.status)
            || "completed".equals(this.status);
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public String getSaleNumber() { return saleNumber; }
  public void setSaleNumber(String saleNumber) { this.saleNumber = saleNumber; }

  public UUID getUserId() { return userId; }
  public void setUserId(UUID userId) { this.userId = userId; }

  public UUID getVendedorId() { return vendedorId; }
  public void setVendedorId(UUID vendedorId) { this.vendedorId = vendedorId; }

  public UUID getCustomerId() { return customerId; }
  public void setCustomerId(UUID customerId) { this.customerId = customerId; }

  public List<VentaItem> getItems() { return items; }
  public void setItems(List<VentaItem> items) { this.items = items; }

  public BigDecimal getSubtotal() { return subtotal; }
  public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }

  public BigDecimal getDiscount() { return discount; }
  public void setDiscount(BigDecimal discount) { this.discount = discount; }

  public BigDecimal getTax() { return tax; }
  public void setTax(BigDecimal tax) { this.tax = tax; }

  public BigDecimal getTotal() { return total; }
  public void setTotal(BigDecimal total) { this.total = total; }

  public String getPaymentMethod() { return paymentMethod; }
  public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }

  public String getNotes() { return notes; }
  public void setNotes(String notes) { this.notes = notes; }

  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String createdBy) { this.createdBy = createdBy; }

  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
