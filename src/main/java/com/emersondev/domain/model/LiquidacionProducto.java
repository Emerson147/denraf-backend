package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;

public class LiquidacionProducto {

  private Producto producto;
  private Integer diasSinVender;
  private Integer feriasSinVender;     // ← nuevo campo clave
  private Double rotacionPorFeria;     // ← nuevo campo clave
  private BigDecimal precioConDescuento20;
  private BigDecimal precioConDescuento30;
  private BigDecimal precioConDescuento40;
  private BigDecimal precioCongelado;
  private String estado; // ACTIVO, LENTO, CONGELADO
  private BigDecimal capitalCongelado;
  private BigDecimal potencialRecuperacion; // ← nuevo campo

  public LiquidacionProducto() {}

  public void calcularPrecios() {
    BigDecimal precio = producto.getPrice();
    BigDecimal costo = producto.getCost();
    Integer stock = producto.getStock();

    this.precioConDescuento20 = calcularPrecioConDescuento(precio, 0.20);
    this.precioConDescuento30 = calcularPrecioConDescuento(precio, 0.30);
    this.precioConDescuento40 = calcularPrecioConDescuento(precio, 0.40);

    // Precio congelado — mínimo para no perder dinero (+10% sobre costo)
    this.precioCongelado = costo
            .multiply(BigDecimal.valueOf(1.10))
            .setScale(2, RoundingMode.HALF_UP);

    // Capital atrapado en este producto
    this.capitalCongelado = costo
            .multiply(BigDecimal.valueOf(stock));

    // Potencial de recuperación vendiendo al -20%
    this.potencialRecuperacion = precioConDescuento20
            .subtract(costo)
            .multiply(BigDecimal.valueOf(stock));
  }

  private BigDecimal calcularPrecioConDescuento(
          BigDecimal precio, double porcentaje) {
    return precio
            .subtract(precio.multiply(BigDecimal.valueOf(porcentaje)))
            .setScale(2, RoundingMode.HALF_UP);
  }

  // Getters y Setters
  public Producto getProducto() { return producto; }
  public void setProducto(Producto producto) { this.producto = producto; }

  public Integer getDiasSinVender() { return diasSinVender; }
  public void setDiasSinVender(Integer d) { this.diasSinVender = d; }

  public Integer getFeriasSinVender() { return feriasSinVender; }
  public void setFeriasSinVender(Integer f) { this.feriasSinVender = f; }

  public Double getRotacionPorFeria() { return rotacionPorFeria; }
  public void setRotacionPorFeria(Double r) { this.rotacionPorFeria = r; }

  public BigDecimal getPrecioConDescuento20() { return precioConDescuento20; }
  public void setPrecioConDescuento20(BigDecimal p) { this.precioConDescuento20 = p; }

  public BigDecimal getPrecioConDescuento30() { return precioConDescuento30; }
  public void setPrecioConDescuento30(BigDecimal p) { this.precioConDescuento30 = p; }

  public BigDecimal getPrecioConDescuento40() { return precioConDescuento40; }
  public void setPrecioConDescuento40(BigDecimal p) { this.precioConDescuento40 = p; }

  public BigDecimal getPrecioCongelado() { return precioCongelado; }
  public void setPrecioCongelado(BigDecimal p) { this.precioCongelado = p; }

  public String getEstado() { return estado; }
  public void setEstado(String estado) { this.estado = estado; }

  public BigDecimal getCapitalCongelado() { return capitalCongelado; }
  public void setCapitalCongelado(BigDecimal c) { this.capitalCongelado = c; }

  public BigDecimal getPotencialRecuperacion() { return potencialRecuperacion; }
  public void setPotencialRecuperacion(BigDecimal p) { this.potencialRecuperacion = p; }
}