package com.emersondev.application.usecase;

import com.emersondev.application.usecase.dashboard.ObtenerDashboardUseCase;
import com.emersondev.application.usecase.reportes.ObtenerReporteUseCase;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.Dashboard;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ConfiguracionRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.infrastructure.persistence.entity.VentaEntity;
import com.emersondev.infrastructure.persistence.mapper.VentaMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Precision financiera, promedio movil por fecha y VentaMapper")
class FinanzasYReportesPrecisionTest {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  @Mock
  private VentaRepository ventaRepository;

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private ConfiguracionRepository configuracionRepository;

  @InjectMocks
  private ObtenerDashboardUseCase dashboardUseCase;

  @InjectMocks
  private ObtenerReporteUseCase reporteUseCase;

  @Test
  @DisplayName("Dashboard preserva decimales exactos en Top Productos, resta descuentos y tolera cost=null")
  void dashboard_preservaCentimosYNoFallaConCostoNulo() {
    UUID productId = UUID.randomUUID();
    Producto producto = new Producto();
    producto.setId(productId);
    producto.setName("Polo Urbano");
    producto.setCategoria("Polos");
    producto.setPrice(new BigDecimal("29.99"));
    producto.setCost(new BigDecimal("15.00"));
    producto.setStock(10);
    producto.setStatus("active");

    Producto productoSinCosto = new Producto();
    productoSinCosto.setId(UUID.randomUUID());
    productoSinCosto.setName("Accesorio");
    productoSinCosto.setPrice(new BigDecimal("10.00"));
    productoSinCosto.setCost(null);
    productoSinCosto.setStock(5);
    productoSinCosto.setStatus("active");

    VentaItem item = new VentaItem();
    item.setProductId(productId);
    item.setProductName("Polo Urbano");
    item.setQuantity(3);
    item.setUnitPrice(new BigDecimal("29.99"));
    item.setUnitCost(new BigDecimal("15.00"));
    item.setSubtotal(new BigDecimal("89.97"));

    Venta venta = new Venta();
    venta.setId(UUID.randomUUID());
    venta.setStatus("completed");
    venta.setSubtotal(new BigDecimal("89.97"));
    venta.setDiscount(new BigDecimal("4.97"));
    venta.setTotal(new BigDecimal("85.00"));
    venta.setCreatedAt(LocalDateTime.now(ZONA_PERU).minusMinutes(5));
    venta.setItems(List.of(item));

    when(ventaRepository.findByStatusAndFecha(eq("completed"), any(), any())).thenReturn(List.of(venta));
    when(productoRepository.findAll()).thenReturn(List.of(producto, productoSinCosto));
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());
    when(ventaRepository.findByFecha(any(), any())).thenReturn(List.of(venta));

    Dashboard dashboard = dashboardUseCase.ejecutar("hoy");

    assertThat(dashboard.getTopProductos()).singleElement().satisfies(tp ->
            assertThat(tp.ingresos()).isEqualByComparingTo(new BigDecimal("89.97")));
    // Ganancia bruta = (29.99 - 15.00)*3 = 44.97; menos descuento 4.97 = 40.00
    assertThat(dashboard.getGananciaNeta()).isEqualByComparingTo(new BigDecimal("40.00"));
    verify(ventaRepository, never()).findByStatus("completed");
  }

  @Test
  @DisplayName("Dashboard sin ventas reporta 'Sin ventas' como mejor dia en lugar de 'Lunes'")
  void dashboardSinVentas_reportaSinVentas() {
    when(ventaRepository.findByStatusAndFecha(eq("completed"), any(), any())).thenReturn(List.of());
    when(productoRepository.findAll()).thenReturn(List.of());
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());
    when(ventaRepository.findByFecha(any(), any())).thenReturn(List.of());

    Dashboard dashboard = dashboardUseCase.ejecutar("semana");

    assertThat(dashboard.getMejorDiaSemana()).isEqualTo("Sin ventas");
    assertThat(dashboard.getIngresosMejorDia()).isEqualByComparingTo(BigDecimal.ZERO);
  }

  @Test
  @DisplayName("Dashboard soporta rango custom, umbral global de stock, top por ingresos y anuladas en actividad")
  void dashboard_customRangeUmbralGlobalYTopPorIngresos() {
    UUID pLowMarginHighRevId = UUID.randomUUID();
    UUID pHighMarginLowRevId = UUID.randomUUID();

    Producto p1 = new Producto();
    p1.setId(pLowMarginHighRevId);
    p1.setName("Pantalon");
    p1.setCategoria("Jeans");
    p1.setCost(new BigDecimal("60.00"));
    p1.setStock(3);
    p1.setMinStock(1);
    p1.setStatus("active");

    Producto p2 = new Producto();
    p2.setId(pHighMarginLowRevId);
    p2.setName("Polo");
    p2.setCategoria("Polos");
    p2.setCost(new BigDecimal("10.00"));
    p2.setStock(0);
    p2.setMinStock(2);
    p2.setStatus("active");

    VentaItem i1 = new VentaItem();
    i1.setProductId(pLowMarginHighRevId);
    i1.setProductName("Pantalon");
    i1.setQuantity(10);
    i1.setUnitPrice(new BigDecimal("100.00"));
    i1.setUnitCost(new BigDecimal("60.00"));
    i1.setSubtotal(new BigDecimal("1000.00"));

    VentaItem i2 = new VentaItem();
    i2.setProductId(pHighMarginLowRevId);
    i2.setProductName("Polo");
    i2.setQuantity(2);
    i2.setUnitPrice(new BigDecimal("50.00"));
    i2.setUnitCost(new BigDecimal("10.00"));
    i2.setSubtotal(new BigDecimal("100.00"));

    Venta completada = new Venta();
    completada.setId(UUID.randomUUID());
    completada.setSaleNumber("VENTA-0050");
    completada.setStatus("completed");
    completada.setTotal(new BigDecimal("1100.00"));
    completada.setCreatedAt(LocalDateTime.of(2026, 12, 10, 14, 0));
    completada.setItems(List.of(i1, i2));

    Venta anulada = new Venta();
    anulada.setId(UUID.randomUUID());
    anulada.setSaleNumber("VENTA-0051");
    anulada.setStatus("cancelled");
    anulada.setTotal(new BigDecimal("90.00"));
    anulada.setCreatedAt(LocalDateTime.of(2026, 12, 11, 15, 0));

    when(ventaRepository.findByStatusAndFecha(eq("completed"), any(), any())).thenReturn(List.of(completada));
    when(ventaRepository.findByFecha(any(), any())).thenReturn(List.of(completada, anulada));
    when(productoRepository.findAll()).thenReturn(List.of(p1, p2));
    when(configuracionRepository.obtenerConfiguracionGlobal())
            .thenReturn(Optional.of(Configuracion.builder().lowStockThreshold(5).build()));

    Dashboard dashboard = dashboardUseCase.ejecutar(
            "custom",
            LocalDate.of(2026, 12, 9),
            LocalDate.of(2026, 12, 12));

    assertThat(dashboard.getIngresosSemana()).isEqualByComparingTo(new BigDecimal("1100.00"));
    assertThat(dashboard.getVentasPorDia()).hasSize(4); // 09, 10, 11, 12 dic
    assertThat(dashboard.getProductosRentables().get(0).nombre()).isEqualTo("Pantalon");
    assertThat(dashboard.getProductosStockBajo()).extracting(Producto::getName)
            .containsExactly("Polo", "Pantalon"); // stock 0 primero, luego 3 <= umbral 5
    assertThat(dashboard.getActividadReciente()).extracting(Venta::getStatus)
            .containsExactly("cancelled", "completed");
    assertThat(dashboard.getProyeccion().tendencia()).isNotBlank();
  }

  @Test
  @DisplayName("Reporte preserva decimales en Top/ABC y promedia las ULTIMAS 4 ferias por fecha (no las 4 mas altas)")
  void reporte_preservaDecimalesYPromediaPorFechaReciente() {
    UUID productId = UUID.randomUUID();
    Producto p = new Producto();
    p.setId(productId);
    p.setName("Casaca");
    p.setCategoria("Casacas");
    p.setCost(new BigDecimal("50.00"));

    // 5 jueves historicos: el mas antiguo tuvo venta gigante (10,000), los 4 mas recientes tuvieron 100 c/u
    LocalDateTime baseJueves = LocalDateTime.of(2026, 10, 1, 12, 0); // Jueves
    Venta antiguaGigante = crearVentaSimple(productId, "10000.00", baseJueves.minusWeeks(10));
    Venta j1 = crearVentaSimple(productId, "100.50", baseJueves);
    Venta j2 = crearVentaSimple(productId, "100.50", baseJueves.plusWeeks(1));
    Venta j3 = crearVentaSimple(productId, "100.50", baseJueves.plusWeeks(2));
    Venta j4 = crearVentaSimple(productId, "100.50", baseJueves.plusWeeks(3));

    when(ventaRepository.findByStatus("completed"))
            .thenReturn(List.of(antiguaGigante, j1, j2, j3, j4));
    when(productoRepository.findAll()).thenReturn(List.of(p));

    ReporteVentas reporte = reporteUseCase.ejecutar(
            baseJueves.minusDays(1),
            baseJueves.plusWeeks(4),
            "mes");

    // Promedio movil de los ultimos 4 jueves DEBE ser 100.50 (ignora la feria antigua de 10,000)
    assertThat(reporte.getPromedioMovilJueves())
            .isEqualByComparingTo(new BigDecimal("100.50"));
    assertThat(reporte.getTopProductos()).singleElement().satisfies(tp ->
            assertThat(tp.ingresos()).isEqualByComparingTo(new BigDecimal("402.00")));
    assertThat(reporte.getIngresosFeriaJueves())
            .isEqualByComparingTo(new BigDecimal("402.00"));
    assertThat(reporte.getTendenciaJueves()).isEqualTo("Estable");
  }

  @Test
  @DisplayName("Reporte calcula metodos de pago, ventas por hora, descuentos y anuladas reales")
  void reporte_calculaMetodosPagoHorasDescuentosYAnuladas() {
    UUID productId = UUID.randomUUID();
    Producto p = new Producto();
    p.setId(productId);
    p.setName("Pantalon");
    p.setCategoria("Jeans");
    p.setCost(new BigDecimal("40.00"));

    LocalDateTime jueves15 = LocalDateTime.of(2026, 12, 24, 15, 30);
    LocalDateTime viernes10 = LocalDateTime.of(2026, 12, 25, 10, 15);

    Venta v1 = crearVentaSimple(productId, "200.00", jueves15);
    v1.setPaymentMethod("yape");
    v1.setDiscount(new BigDecimal("15.00"));

    Venta v2 = new Venta();
    v2.setId(UUID.randomUUID());
    v2.setStatus("completed");
    v2.setTotal(new BigDecimal("120.00"));
    v2.setDiscount(new BigDecimal("5.00"));
    v2.setPaymentMethod("cash");
    v2.setCreatedBy("Vendedor");
    v2.setCreatedAt(viernes10);
    v2.setItems(v1.getItems());

    Venta anulada = new Venta();
    anulada.setId(UUID.randomUUID());
    anulada.setStatus("cancelled");
    anulada.setTotal(new BigDecimal("85.00"));
    anulada.setCreatedAt(viernes10.plusHours(1));

    when(ventaRepository.findByStatus("completed")).thenReturn(List.of(v1, v2));
    when(ventaRepository.findByStatusAndFecha(eq("cancelled"), any(), any())).thenReturn(List.of(anulada));
    when(productoRepository.findAll()).thenReturn(List.of(p));

    ReporteVentas reporte = reporteUseCase.ejecutar(
            jueves15.minusDays(1),
            viernes10.plusDays(1),
            "semana");

    assertThat(reporte.getTotalDescuentos()).isEqualByComparingTo(new BigDecimal("20.00"));
    assertThat(reporte.getVentasAnuladas()).isEqualTo(1);
    assertThat(reporte.getMontoAnuladas()).isEqualByComparingTo(new BigDecimal("85.00"));
    assertThat(reporte.getVentasPorMetodoPago())
            .containsEntry("yape", new BigDecimal("200.00"))
            .containsEntry("cash", new BigDecimal("120.00"));
    assertThat(reporte.getVentasPorHora()).hasSize(2);
    assertThat(reporte.getVentasPorHora().get(0).diaSemana()).isEqualTo("Jueves");
    assertThat(reporte.getVentasPorHora().get(0).hora()).isEqualTo(15);
    assertThat(reporte.getVentasPorHora().get(0).ingresos()).isEqualByComparingTo(new BigDecimal("200.00"));
  }

  @Test
  @DisplayName("VentaMapper preserva varianteId, unitCost y version, y entrega lista mutable a Hibernate")
  void ventaMapper_preservaVarianteIdUnitCostYListaMutable() {
    VentaMapper mapper = new VentaMapper();
    UUID varianteId = UUID.randomUUID();
    UUID productId = UUID.randomUUID();

    VentaItem item = new VentaItem();
    item.setProductId(productId);
    item.setVarianteId(varianteId);
    item.setProductName("Casaca");
    item.setQuantity(2);
    item.setUnitPrice(new BigDecimal("99.90"));
    item.setUnitCost(new BigDecimal("45.50"));
    item.setSubtotal(new BigDecimal("199.80"));

    Venta venta = new Venta();
    venta.setSaleNumber("VENTA-0099");
    venta.setVersion(3L);
    venta.setItems(List.of(item));

    VentaEntity entity = mapper.toEntity(venta);
    assertThat(entity.getVersion()).isEqualTo(3L);
    assertThat(entity.getItems()).hasSize(1);
    assertThat(entity.getItems().get(0).getVarianteId()).isEqualTo(varianteId);
    assertThat(entity.getItems().get(0).getUnitCost()).isEqualByComparingTo(new BigDecimal("45.50"));
    // Verificar mutabilidad de la coleccion para Hibernate @OneToMany
    entity.getItems().clear();
    assertThat(entity.getItems()).isEmpty();

    Venta roundTrip = mapper.toDomain(mapper.toEntity(venta));
    assertThat(roundTrip.getVersion()).isEqualTo(3L);
    assertThat(roundTrip.getItems().get(0).getVarianteId()).isEqualTo(varianteId);
    assertThat(roundTrip.getItems().get(0).getUnitCost()).isEqualByComparingTo(new BigDecimal("45.50"));
  }

  private Venta crearVentaSimple(UUID productId, String monto, LocalDateTime fecha) {
    assertThat(fecha.getDayOfWeek()).isEqualTo(DayOfWeek.THURSDAY);
    BigDecimal total = new BigDecimal(monto);
    VentaItem item = new VentaItem();
    item.setProductId(productId);
    item.setProductName("Casaca");
    item.setQuantity(1);
    item.setUnitPrice(total);
    item.setUnitCost(new BigDecimal("50.00"));
    item.setSubtotal(total);

    Venta v = new Venta();
    v.setId(UUID.randomUUID());
    v.setStatus("completed");
    v.setTotal(total);
    v.setCreatedBy("Vendedor");
    v.setCreatedAt(fecha);
    v.setItems(List.of(item));
    return v;
  }
}
