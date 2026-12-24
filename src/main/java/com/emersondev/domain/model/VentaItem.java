package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VentaItem {

  private UUID id;
  private UUID saleId;
  private UUID productId;
  private UUID varianteId;
  private String productName;
  private Integer quantity;
  private String size;
  private String color;
  private BigDecimal unitPrice;
  private BigDecimal unitCost;
  private BigDecimal subtotal;

  public void calcularSubtotal() {
    if (this.unitPrice == null || this.quantity == null) {
      this.subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
      return;
    }
    this.subtotal = this.unitPrice
            .multiply(BigDecimal.valueOf(this.quantity))
            .setScale(2, RoundingMode.HALF_UP);
  }
}
