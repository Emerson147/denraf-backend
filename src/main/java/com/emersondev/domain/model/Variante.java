package com.emersondev.domain.model;

import com.emersondev.domain.exception.StockInsuficienteException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class Variante {

  private UUID id;
  private UUID productId;
  private String size;
  private String color;
  private Integer stock;
  private String barcode;
  private Long version;

  public boolean tieneStock() {
    return this.stock != null && this.stock > 0;
  }

  public void descontarStock(int cantidad) {
    if (cantidad <= 0) {
      throw new IllegalArgumentException("La cantidad a descontar debe ser mayor a 0");
    }
    int stockActual = this.stock != null ? this.stock : 0;
    if (cantidad > stockActual) {
      throw new StockInsuficienteException(
              "variante " + this.size + " - " + this.color);
    }
    this.stock = stockActual - cantidad;
  }

  public void restaurarStock(int cantidad) {
    if (cantidad <= 0) {
      throw new IllegalArgumentException("La cantidad a restaurar debe ser mayor a 0");
    }
    int stockActual = this.stock != null ? this.stock : 0;
    this.stock = stockActual + cantidad;
  }
}
