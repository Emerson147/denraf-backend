package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.util.UUID;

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
  private BigDecimal subtotal;

  public VentaItem() {}

  // Regla de negocio — calcular subtotal
  public void calcularSubtotal() {
    this.subtotal = this.unitPrice
            .multiply(BigDecimal.valueOf(this.quantity));
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public UUID getSaleId() { return saleId; }
  public void setSaleId(UUID saleId) { this.saleId = saleId; }

  public UUID getProductId() { return productId; }
  public void setProductId(UUID productId) { this.productId = productId; }

  public UUID getVarianteId() { return varianteId; }
  public void setVarianteId(UUID varianteId) { this.varianteId = varianteId; }

  public String getProductName() { return productName; }
  public void setProductName(String productName) { this.productName = productName; }

  public Integer getQuantity() { return quantity; }
  public void setQuantity(Integer quantity) { this.quantity = quantity; }

  public String getSize() { return size; }
  public void setSize(String size) { this.size = size; }

  public String getColor() { return color; }
  public void setColor(String color) { this.color = color; }

  public BigDecimal getUnitPrice() { return unitPrice; }
  public void setUnitPrice(BigDecimal unitPrice) { this.unitPrice = unitPrice; }

  public BigDecimal getSubtotal() { return subtotal; }
  public void setSubtotal(BigDecimal subtotal) { this.subtotal = subtotal; }
}
