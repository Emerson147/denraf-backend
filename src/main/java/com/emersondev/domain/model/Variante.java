package com.emersondev.domain.model;

import java.util.UUID;

public class Variante {

  private UUID id;
  private UUID productId;
  private String size;
  private String color;
  private Integer stock;
  private String barcode;

  public Variante() {}

  // Regla de negocio — tiene stock disponible
  public boolean tieneStock() {
    return this.stock != null && this.stock > 0;
  }

  // Regla de negocio — descontar stock
  public void descontarStock(int cantidad) {
    if (cantidad > this.stock) {
      throw new RuntimeException(
              "Stock insuficiente para variante " +
                      this.size + " - " + this.color);
    }
    this.stock -= cantidad;
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public UUID getProductId() { return productId; }
  public void setProductId(UUID productId) { this.productId = productId; }

  public String getSize() { return size; }
  public void setSize(String size) { this.size = size; }

  public String getColor() { return color; }
  public void setColor(String color) { this.color = color; }

  public Integer getStock() { return stock; }
  public void setStock(Integer stock) { this.stock = stock; }

  public String getBarcode() { return barcode; }
  public void setBarcode(String barcode) { this.barcode = barcode; }
}
