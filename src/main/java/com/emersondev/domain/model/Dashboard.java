package com.emersondev.domain.model;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class Dashboard {

  // Resumen ejecutivo
  private Integer ventasHoy;
  private BigDecimal ingresosHoy;
  private BigDecimal ingresosSemana;
  private BigDecimal gananciaNeta;
  private BigDecimal inversionTotal;
  private String mejorDiaSemana;
  private BigDecimal ingresosMejorDia;

  // Analisis avanzado
  private BigDecimal margenRentabilidad;
  private BigDecimal roi;
  private BigDecimal ticketPromedio;

  // Comparativa
  private BigDecimal ingresosSemanaAnterior;
  private BigDecimal crecimientoSemanal;

  // Top productos
  private List<TopProducto> topProductos;

  // Ventas por dia de la semana
  private Map<String, BigDecimal> ventasPorDia;

  private List<Venta> actividadReciente;
  private List<ProductoRentable> productosRentables;
  private List<Producto> productosStockBajo;
  private ProyeccionSemana proyeccion;
  private BigDecimal conversion;

  public record TopProducto(
          String nombre,
          String categoria,
          Integer unidadesVendidas,
          BigDecimal ingresos
  ) {
  }

  public record ProductoRentable(
          String nombre,
          String categoria,
          Integer unidadesVendidas,
          BigDecimal ingresos,
          BigDecimal margen,
          BigDecimal gananciaGenerada
  ) {
  }

  public record ProyeccionSemana(
          BigDecimal ingresosEstimados,
          Long ventasEstimadas,
          String confianza,
          String tendencia
  ) {
    public ProyeccionSemana(
            BigDecimal ingresosEstimados,
            Long ventasEstimadas,
            String confianza) {
      this(ingresosEstimados, ventasEstimadas, confianza, "Estable");
    }
  }
}
