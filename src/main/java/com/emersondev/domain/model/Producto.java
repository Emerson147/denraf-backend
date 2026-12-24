package com.emersondev.domain.model;

import com.emersondev.domain.exception.StockInsuficienteException;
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
public class Producto {

  private UUID id;
  private String name;
  private String categoria;
  private String brand;
  private BigDecimal price;
  private BigDecimal cost;
  private Integer stock;
  private Integer minStock;
  private List<String> sizes;
  private List<String> colors;
  private String image;
  private String barcode;
  private String status;
  private Long version;
  private LocalDateTime createdAt;
  private LocalDateTime updatedAt;
  private List<Variante> variantes;

  public boolean tieneStockBajo() {
    if (this.stock == null || this.minStock == null) {
      return false;
    }
    return this.stock <= this.minStock;
  }

  public boolean estaActivo() {
    return "active".equals(this.status);
  }

  public BigDecimal calcularGanancia() {
    if (this.price == null || this.cost == null) {
      return BigDecimal.ZERO;
    }
    return this.price.subtract(this.cost);
  }

  public void descontarStock(int cantidad) {
    if (cantidad <= 0) {
      throw new IllegalArgumentException("La cantidad a descontar debe ser mayor a 0");
    }
    int stockActual = this.stock != null ? this.stock : 0;
    if (stockActual < cantidad) {
      throw new StockInsuficienteException(this.name);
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
