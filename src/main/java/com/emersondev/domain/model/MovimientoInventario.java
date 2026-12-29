package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MovimientoInventario {

  private UUID id;
  private String movementNumber;
  private String type; // entrada | ajuste
  private UUID productId;
  private UUID varianteId;
  private String productName;
  private String size;
  private String color;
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

  public void calcularTotalCost() {
    if (this.unitCost == null) {
      return;
    }
    int unidadesCalculo;
    if (esAjuste() && this.quantityBefore != null && this.quantityAfter != null) {
      unidadesCalculo = Math.abs(this.quantityAfter - this.quantityBefore);
    } else if (this.quantity != null) {
      unidadesCalculo = this.quantity;
    } else {
      return;
    }
    this.totalCost = this.unitCost
            .multiply(BigDecimal.valueOf(unidadesCalculo))
            .setScale(2, RoundingMode.HALF_UP);
  }

  public boolean esEntrada() {
    return "entrada".equals(this.type);
  }

  public boolean esAjuste() {
    return "ajuste".equals(this.type);
  }
}
