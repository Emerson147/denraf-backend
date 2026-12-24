package com.emersondev.domain.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Getter
@Setter
@NoArgsConstructor
public class LiquidacionProducto {

  private Producto producto;
  private Integer diasSinVender;
  private Integer feriasSinVender;
  private Double rotacionPorFeria;
  private BigDecimal precioConDescuento20;
  private BigDecimal precioConDescuento30;
  private BigDecimal precioConDescuento40;
  private BigDecimal precioCongelado;
  private String estado; // ACTIVO, LENTO, CONGELADO
  private BigDecimal capitalCongelado;
  private BigDecimal potencialRecuperacion;

  public void calcularPrecios() {
    BigDecimal precio = producto != null && producto.getPrice() != null
            ? producto.getPrice()
            : BigDecimal.ZERO;
    BigDecimal costo = producto != null && producto.getCost() != null
            ? producto.getCost()
            : BigDecimal.ZERO;
    int stock = producto != null && producto.getStock() != null
            ? producto.getStock()
            : 0;

    this.precioConDescuento20 = calcularPrecioConDescuento(precio, "0.20");
    this.precioConDescuento30 = calcularPrecioConDescuento(precio, "0.30");
    this.precioConDescuento40 = calcularPrecioConDescuento(precio, "0.40");

    // Precio congelado: minimo para no perder capital (+10% sobre costo)
    this.precioCongelado = costo
            .multiply(new BigDecimal("1.10"))
            .setScale(2, RoundingMode.HALF_UP);

    // Capital atrapado en inventario para este producto
    this.capitalCongelado = costo
            .multiply(BigDecimal.valueOf(stock))
            .setScale(2, RoundingMode.HALF_UP);

    // Potencial de recuperacion vendiendo al -20%
    this.potencialRecuperacion = precioConDescuento20
            .subtract(costo)
            .multiply(BigDecimal.valueOf(stock))
            .setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal calcularPrecioConDescuento(BigDecimal precio, String porcentaje) {
    return precio
            .subtract(precio.multiply(new BigDecimal(porcentaje)))
            .setScale(2, RoundingMode.HALF_UP);
  }
}
