package com.emersondev.domain.model;

import com.emersondev.application.usecase.dashboard.ObtenerDashboardUseCase.ProductoRentable;
import com.emersondev.application.usecase.dashboard.ObtenerDashboardUseCase.ProyeccionSemana;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class Dashboard {

  // Resumen ejecutivo
  private Integer ventasHoy;
  private BigDecimal ingresosHoy;
  private BigDecimal ingresosSemana;
  private BigDecimal gananciaНета;
  private BigDecimal inversionTotal;
  private String mejorDiaSemana;
  private BigDecimal ingresosMejorDia;

  // Análisis avanzado
  private BigDecimal margenRentabilidad;
  private BigDecimal roi;
  private BigDecimal ticketPromedio;

  // Comparativa
  private BigDecimal ingresosSemanaAnterior;
  private BigDecimal crecimientoSemanal;

  // Top productos
  private List<TopProducto> topProductos;

  // Ventas por día de la semana
  private Map<String, BigDecimal> ventasPorDia;

  private List<Venta> actividadReciente;
  private List<ProductoRentable> productosRentables;
  private List<Producto> productosStockBajo;
  private ProyeccionSemana proyeccion;
  private BigDecimal conversion;

  public Dashboard() {}

  // Clase interna para top productos
  public static class TopProducto {
    private String nombre;
    private String categoria;
    private Integer unidadesVendidas;
    private BigDecimal ingresos;

    public TopProducto() {}

    public TopProducto(String nombre, String categoria,
                       Integer unidadesVendidas, BigDecimal ingresos) {
      this.nombre = nombre;
      this.categoria = categoria;
      this.unidadesVendidas = unidadesVendidas;
      this.ingresos = ingresos;
    }

    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public Integer getUnidadesVendidas() { return unidadesVendidas; }
    public void setUnidadesVendidas(Integer u) { this.unidadesVendidas = u; }

    public BigDecimal getIngresos() { return ingresos; }
    public void setIngresos(BigDecimal ingresos) { this.ingresos = ingresos; }
  }

  public Integer getVentasHoy() { return ventasHoy; }
  public void setVentasHoy(Integer v) { this.ventasHoy = v; }

  public BigDecimal getIngresosHoy() { return ingresosHoy; }
  public void setIngresosHoy(BigDecimal i) { this.ingresosHoy = i; }

  public BigDecimal getIngresosSemana() { return ingresosSemana; }
  public void setIngresosSemana(BigDecimal i) { this.ingresosSemana = i; }

  public BigDecimal getGananciaNeta() { return gananciaНета; }
  public void setGananciaNeta(BigDecimal g) { this.gananciaНета = g; }

  public BigDecimal getInversionTotal() { return inversionTotal; }
  public void setInversionTotal(BigDecimal i) { this.inversionTotal = i; }

  public String getMejorDiaSemana() { return mejorDiaSemana; }
  public void setMejorDiaSemana(String m) { this.mejorDiaSemana = m; }

  public BigDecimal getIngresosMejorDia() { return ingresosMejorDia; }
  public void setIngresosMejorDia(BigDecimal i) { this.ingresosMejorDia = i; }

  public BigDecimal getMargenRentabilidad() { return margenRentabilidad; }
  public void setMargenRentabilidad(BigDecimal m) { this.margenRentabilidad = m; }

  public BigDecimal getRoi() { return roi; }
  public void setRoi(BigDecimal roi) { this.roi = roi; }

  public BigDecimal getTicketPromedio() { return ticketPromedio; }
  public void setTicketPromedio(BigDecimal t) { this.ticketPromedio = t; }

  public BigDecimal getIngresosSemanaAnterior() { return ingresosSemanaAnterior; }
  public void setIngresosSemanaAnterior(BigDecimal i) { this.ingresosSemanaAnterior = i; }

  public BigDecimal getCrecimientoSemanal() { return crecimientoSemanal; }
  public void setCrecimientoSemanal(BigDecimal c) { this.crecimientoSemanal = c; }

  public List<TopProducto> getTopProductos() { return topProductos; }
  public void setTopProductos(List<TopProducto> t) { this.topProductos = t; }

  public Map<String, BigDecimal> getVentasPorDia() { return ventasPorDia; }
  public void setVentasPorDia(Map<String, BigDecimal> v) { this.ventasPorDia = v; }

  public List<Venta> getActividadReciente() { return actividadReciente; }
  public void setActividadReciente(List<Venta> a) {
    this.actividadReciente = a; }

  public List<ProductoRentable> getProductosRentables() { return productosRentables; }
  public void setProductosRentables(List<ProductoRentable> p) {
    this.productosRentables = p; }

  public List<Producto> getProductosStockBajo() { return productosStockBajo; }
  public void setProductosStockBajo(List<Producto> p) {
    this.productosStockBajo = p; }

  public ProyeccionSemana getProyeccion() { return proyeccion; }
  public void setProyeccion(ProyeccionSemana p) { this.proyeccion = p; }

  public BigDecimal getConversion() { return conversion; }
  public void setConversion(BigDecimal c) { this.conversion = c; }
}
