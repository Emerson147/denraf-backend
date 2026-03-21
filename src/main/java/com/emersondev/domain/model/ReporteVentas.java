package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public class ReporteVentas {

  // Resumen ejecutivo
  private BigDecimal ingresosTotales;
  private BigDecimal gananciaNeta;
  private Integer productosVendidos;
  private Integer totalVentas;
  private BigDecimal ticketPromedio;
  private BigDecimal crecimientoSemanal;

  // Ventas por período
  private Map<String, BigDecimal> ventasPorDia;
  private Map<String, BigDecimal> ventasPorSemana;

  // Ferias vs Tienda
  private String nombreFeriaJueves; // Acobamba
  private String nombreFeriaDomingo; // Paucara
  private BigDecimal ventasFerias;    // jueves + domingo
  private BigDecimal gananciaFerias;
  private BigDecimal ventasTienda;    // lunes a sábado
  private BigDecimal gananciaTienda;
  private String mejorFeria;
  private BigDecimal ingresosMejorFeria;


  // Top productos
  private List<ProductoReporte> topProductos;

  // Distribución por categoría
  private Map<String, BigDecimal> ventasPorCategoria;

  // Ventas por vendedor
  private List<VendedorReporte> ventasPorVendedor;

  // Análisis ABC
  private List<ProductoABC> productosA; // 80% ingresos
  private List<ProductoABC> productosB; // 15% ingresos
  private List<ProductoABC> productosC; // 5% ingresos

  // Tendencia ferias
  private BigDecimal promedioMovilJueves;
  private BigDecimal promedioMovilDomingo;
  private String proximaFeria;
  private BigDecimal prediccionProximaFeria;

  // Período del reporte
  private LocalDateTime desde;
  private LocalDateTime hasta;
  private String periodo;

  public ReporteVentas() {}

  // Records internos
  public record ProductoReporte(
          String nombre,
          String categoria,
          Integer unidadesVendidas,
          BigDecimal ingresos,
          BigDecimal margen) {}

  public record VendedorReporte(
          String nombre,
          Integer totalVentas,
          BigDecimal totalIngresos,
          BigDecimal ticketPromedio,
          Double participacion) {}

  public record ProductoABC(
          String nombre,
          String categoria,
          Integer unidades,
          BigDecimal ingresos,
          Double porcentajeDelTotal,
          String clasificacion) {}

  // Getters y Setters
  public BigDecimal getIngresosTotales() { return ingresosTotales; }
  public void setIngresosTotales(BigDecimal i) { this.ingresosTotales = i; }

  public BigDecimal getGananciaNeta() { return gananciaNeta; }
  public void setGananciaNeta(BigDecimal g) { this.gananciaNeta = g; }

  public Integer getProductosVendidos() { return productosVendidos; }
  public void setProductosVendidos(Integer p) { this.productosVendidos = p; }

  public Integer getTotalVentas() { return totalVentas; }
  public void setTotalVentas(Integer t) { this.totalVentas = t; }

  public BigDecimal getTicketPromedio() { return ticketPromedio; }
  public void setTicketPromedio(BigDecimal t) { this.ticketPromedio = t; }

  public BigDecimal getCrecimientoSemanal() { return crecimientoSemanal; }
  public void setCrecimientoSemanal(BigDecimal c) { this.crecimientoSemanal = c; }

  public Map<String, BigDecimal> getVentasPorDia() { return ventasPorDia; }
  public void setVentasPorDia(Map<String, BigDecimal> v) { this.ventasPorDia = v; }

  public Map<String, BigDecimal> getVentasPorSemana() { return ventasPorSemana; }
  public void setVentasPorSemana(Map<String, BigDecimal> v) { this.ventasPorSemana = v; }

  public String getNombreFeriaJueves() { return nombreFeriaJueves; }

  public void setNombreFeriaJueves(String nombreFeriaJueves) { this.nombreFeriaJueves = nombreFeriaJueves; }

  public String getNombreFeriaDomingo() {
    return nombreFeriaDomingo;
  }

  public void setNombreFeriaDomingo(String nombreFeriaDomingo) {
    this.nombreFeriaDomingo = nombreFeriaDomingo;
  }

  public BigDecimal getVentasFerias() { return ventasFerias; }
  public void setVentasFerias(BigDecimal v) { this.ventasFerias = v; }

  public BigDecimal getGananciaFerias() { return gananciaFerias; }
  public void setGananciaFerias(BigDecimal g) { this.gananciaFerias = g; }

  public BigDecimal getVentasTienda() { return ventasTienda; }
  public void setVentasTienda(BigDecimal v) { this.ventasTienda = v; }

  public BigDecimal getGananciaTienda() { return gananciaTienda; }
  public void setGananciaTienda(BigDecimal g) { this.gananciaTienda = g; }

  public String getMejorFeria() { return mejorFeria; }
  public void setMejorFeria(String m) { this.mejorFeria = m; }

  public BigDecimal getIngresosMejorFeria() { return ingresosMejorFeria; }
  public void setIngresosMejorFeria(BigDecimal i) { this.ingresosMejorFeria = i; }

  public List<ProductoReporte> getTopProductos() { return topProductos; }
  public void setTopProductos(List<ProductoReporte> t) { this.topProductos = t; }

  public Map<String, BigDecimal> getVentasPorCategoria() { return ventasPorCategoria; }
  public void setVentasPorCategoria(Map<String, BigDecimal> v) { this.ventasPorCategoria = v; }

  public List<VendedorReporte> getVentasPorVendedor() { return ventasPorVendedor; }
  public void setVentasPorVendedor(List<VendedorReporte> v) { this.ventasPorVendedor = v; }

  public List<ProductoABC> getProductosA() { return productosA; }
  public void setProductosA(List<ProductoABC> p) { this.productosA = p; }

  public List<ProductoABC> getProductosB() { return productosB; }
  public void setProductosB(List<ProductoABC> p) { this.productosB = p; }

  public List<ProductoABC> getProductosC() { return productosC; }
  public void setProductosC(List<ProductoABC> p) { this.productosC = p; }

  public BigDecimal getPromedioMovilJueves() { return promedioMovilJueves; }
  public void setPromedioMovilJueves(BigDecimal p) { this.promedioMovilJueves = p; }

  public BigDecimal getPromedioMovilDomingo() { return promedioMovilDomingo; }
  public void setPromedioMovilDomingo(BigDecimal p) { this.promedioMovilDomingo = p; }

  public String getProximaFeria() { return proximaFeria; }
  public void setProximaFeria(String p) { this.proximaFeria = p; }

  public BigDecimal getPrediccionProximaFeria() { return prediccionProximaFeria; }
  public void setPrediccionProximaFeria(BigDecimal p) { this.prediccionProximaFeria = p; }

  public LocalDateTime getDesde() { return desde; }
  public void setDesde(LocalDateTime d) { this.desde = d; }

  public LocalDateTime getHasta() { return hasta; }
  public void setHasta(LocalDateTime h) { this.hasta = h; }

  public String getPeriodo() { return periodo; }
  public void setPeriodo(String p) { this.periodo = p; }
}