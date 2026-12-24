package com.emersondev.application.usecase;

import com.emersondev.application.usecase.dashboard.ObtenerDashboardUseCase;
import com.emersondev.application.usecase.reportes.ObtenerReporteUseCase;
import com.emersondev.domain.model.Dashboard;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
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
    when(ventaRepository.findTopByStatusOrderByCreatedAtDesc("completed", 10)).thenReturn(List.of(venta));
    when(productoRepository.findAll()).thenReturn(List.of(producto, productoSinCosto));
    when(productoRepository.findByStockBajo()).thenReturn(List.of());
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
    when(ventaRepository.findTopByStatusOrderByCreatedAtDesc("completed", 10)).thenReturn(List.of());
    when(productoRepository.findAll()).thenReturn(List.of());
    when(productoRepository.findByStockBajo()).thenReturn(List.of());
    when(ventaRepository.findByFecha(any(), any())).thenReturn(List.of());

    Dashboard dashboard = dashboardUseCase.ejecutar("semana");

    assertThat(dashboard.getMejorDiaSemana()).isEqualTo("Sin ventas");
    assertThat(dashboard.getIngresosMejorDia()).isEqualByComparingTo(BigDecimal.ZERO);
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
