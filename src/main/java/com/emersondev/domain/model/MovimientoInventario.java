package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class MovimientoInventario {

  private UUID id;
  private String movementNumber;
  private String type; // entrada | ajuste
  private UUID productId;
  private UUID varianteId;
  private String productName;
  private Integer quantity;
  private Integer quantityBefore;
  private Integer quantityAfter;
  private String reason;
  private String supplier;
  private String invoice;
  private BigDecimal unitCost;
  private BigDecimal totalCost;
  private String createdBy;
  private String notes;
  private LocalDateTime createdAt;

  public MovimientoInventario() {}

  // Regla de negocio — calcular total
  public void calcularTotalCost() {
    if (this.unitCost != null && this.quantity != null) {
      this.totalCost = this.unitCost.multiply(
              BigDecimal.valueOf(this.quantity));
    }
  }

  // Regla de negocio — es una entrada de stock
  public boolean esEntrada() {
    return "entrada".equals(this.type);
  }

  // Regla de negocio — es un ajuste manual
  public boolean esAjuste() {
    return "ajuste".equals(this.type);
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public String getMovementNumber() { return movementNumber; }
  public void setMovementNumber(String m) { this.movementNumber = m; }

  public String getType() { return type; }
  public void setType(String type) { this.type = type; }

  public UUID getProductId() { return productId; }
  public void setProductId(UUID productId) { this.productId = productId; }

  public UUID getVarianteId() { return varianteId; }
  public void setVarianteId(UUID varianteId) { this.varianteId = varianteId; }

  public String getProductName() { return productName; }
  public void setProductName(String p) { this.productName = p; }

  public Integer getQuantity() { return quantity; }
  public void setQuantity(Integer quantity) { this.quantity = quantity; }

  public Integer getQuantityBefore() { return quantityBefore; }
  public void setQuantityBefore(Integer q) { this.quantityBefore = q; }

  public Integer getQuantityAfter() { return quantityAfter; }
  public void setQuantityAfter(Integer q) { this.quantityAfter = q; }

  public String getReason() { return reason; }
  public void setReason(String reason) { this.reason = reason; }

  public String getSupplier() { return supplier; }
  public void setSupplier(String supplier) { this.supplier = supplier; }

  public String getInvoice() { return invoice; }
  public void setInvoice(String invoice) { this.invoice = invoice; }

  public BigDecimal getUnitCost() { return unitCost; }
  public void setUnitCost(BigDecimal u) { this.unitCost = u; }

  public BigDecimal getTotalCost() { return totalCost; }
  public void setTotalCost(BigDecimal t) { this.totalCost = t; }

  public String getCreatedBy() { return createdBy; }
  public void setCreatedBy(String c) { this.createdBy = c; }

  public String getNotes() { return notes; }
  public void setNotes(String notes) { this.notes = notes; }

  public LocalDateTime getCreatedAt() { return createdAt; }
  public void setCreatedAt(LocalDateTime c) { this.createdAt = c; }
}