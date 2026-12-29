package com.emersondev.domain.service;

import com.emersondev.domain.model.LiquidacionProducto;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.ProductoVentaResumen;
import com.emersondev.domain.model.ResumenLiquidacion;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VentaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("LiquidacionService — Algoritmo de ferias y agregacion O(1)")
class LiquidacionServiceTest {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final Clock FIXED_CLOCK = Clock.fixed(
          Instant.parse("2026-10-15T17:00:00Z"), // 2026-10-15 12:00 America/Lima (Jueves)
          ZONA_PERU);

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private VentaRepository ventaRepository;

  private LiquidacionService liquidacionService;

  private Producto productoActivo;
  private Producto productoLento;
  private Producto productoCongelado;

  @BeforeEach
  void setUp() {
    liquidacionService = new LiquidacionService(productoRepository, ventaRepository, FIXED_CLOCK);
    LocalDateTime ahora = LocalDateTime.now(FIXED_CLOCK);

    // 6 dias = 7 dias calendario inclusivos -> exactamente 2 ferias (< 4 -> ACTIVO)
    productoActivo = new Producto();
    productoActivo.setId(UUID.randomUUID());
    productoActivo.setName("Casaca Nueva");
    productoActivo.setCategoria("Casacas");
    productoActivo.setPrice(new BigDecimal("150.00"));
    productoActivo.setCost(new BigDecimal("90.00"));
    productoActivo.setStock(5);
    productoActivo.setStatus("active");
    productoActivo.setCreatedAt(ahora.minusDays(6));

    // 20 dias = 21 dias calendario inclusivos -> exactamente 6 ferias (4..8 -> LENTO)
    productoLento = new Producto();
    productoLento.setId(UUID.randomUUID());
    productoLento.setName("Polo Azul");
    productoLento.setCategoria("Polos");
    productoLento.setPrice(new BigDecimal("35.00"));
    productoLento.setCost(new BigDecimal("18.00"));
    productoLento.setStock(7);
    productoLento.setStatus("active");
    productoLento.setCreatedAt(ahora.minusDays(20));

    // 41 dias = 42 dias calendario inclusivos -> exactamente 12 ferias (> 8 -> CONGELADO)
    productoCongelado = new Producto();
    productoCongelado.setId(UUID.randomUUID());
    productoCongelado.setName("Casaca Drill Antigua");
    productoCongelado.setCategoria("Casacas");
    productoCongelado.setPrice(new BigDecimal("100.00"));
    productoCongelado.setCost(new BigDecimal("60.00"));
    productoCongelado.setStock(3);
    productoCongelado.setStatus("active");
    productoCongelado.setCreatedAt(ahora.minusDays(41));
  }

  @Test
  @DisplayName("calcularLiquidacion clasifica productos usando 1 sola consulta agregada (sin findAll)")
  void calcularLiquidacion_debeClasificarYOrdenarConUnaSolaConsultaAgregada() {
    LocalDateTime ahora = LocalDateTime.now(FIXED_CLOCK);
    ProductoVentaResumen resumenActivo = new ProductoVentaResumen(
            productoActivo.getId(), ahora.minusDays(6), 4L);

    Producto agotadoAntiguo = new Producto();
    agotadoAntiguo.setId(UUID.randomUUID());
    agotadoAntiguo.setName("Polo Agotado");
    agotadoAntiguo.setCategoria("Polos");
    agotadoAntiguo.setPrice(new BigDecimal("50.00"));
    agotadoAntiguo.setCost(new BigDecimal("25.00"));
    agotadoAntiguo.setStock(0);
    agotadoAntiguo.setStatus("active");
    agotadoAntiguo.setCreatedAt(ahora.minusDays(60));

    when(productoRepository.findByStatus("active"))
            .thenReturn(List.of(productoActivo, productoLento, productoCongelado, agotadoAntiguo));
    when(ventaRepository.findResumenVentasPorProducto(any(LocalDateTime.class)))
            .thenReturn(List.of(resumenActivo));

    List<LiquidacionProducto> resultado = liquidacionService.calcularLiquidacion();

    // Excluye agotados (stock=0) para no inflar SKUs congelados sin mercaderia liquidable
    assertThat(resultado).hasSize(3);
    assertThat(resultado.get(0).getProducto().getName()).isEqualTo("Casaca Drill Antigua");
    assertThat(resultado.get(0).getEstado()).isEqualTo("CONGELADO");
    assertThat(resultado.get(0).getFeriasSinVender()).isEqualTo(12);
    assertThat(resultado.get(0).getRotacionPorFeria()).isEqualTo(0.0);

    assertThat(resultado.get(1).getProducto().getName()).isEqualTo("Polo Azul");
    assertThat(resultado.get(1).getEstado()).isEqualTo("LENTO");
    assertThat(resultado.get(1).getFeriasSinVender()).isEqualTo(6);

    assertThat(resultado.get(2).getProducto().getName()).isEqualTo("Casaca Nueva");
    assertThat(resultado.get(2).getEstado()).isEqualTo("ACTIVO");
    assertThat(resultado.get(2).getFeriasSinVender()).isEqualTo(2);
    assertThat(resultado.get(2).getRotacionPorFeria()).isEqualTo(0.5);

    verify(ventaRepository, times(1)).findResumenVentasPorProducto(any(LocalDateTime.class));
    verify(ventaRepository, never()).findAll();
  }

  @Test
  @DisplayName("calcularFeriasSinVender devuelve conteo exacto para semanas completas")
  void calcularFeriasSinVender_debeContarJuevesYDomingosCorrectamente() {
    assertThat(liquidacionService.calcularFeriasSinVender(6)).isEqualTo(2);
    assertThat(liquidacionService.calcularFeriasSinVender(20)).isEqualTo(6);
    assertThat(liquidacionService.calcularFeriasSinVender(41)).isEqualTo(12);
  }

  @Test
  @DisplayName("calcularFeriasSinVender con cero o dias negativos retorna exactamente 0")
  void calcularFeriasSinVender_conCeroONegativos_debeRetornarCero() {
    assertThat(liquidacionService.calcularFeriasSinVender(0)).isEqualTo(0);
    assertThat(liquidacionService.calcularFeriasSinVender(-5)).isEqualTo(0);
  }

  @Test
  @DisplayName("calcularPrecios calcula descuentos, precio congelado, capital atrapado y tolera nulos")
  void calcularPrecios_debeCalcularDescuentosYCapitalCorrectamente() {
    LiquidacionProducto liq = new LiquidacionProducto();
    liq.setProducto(productoCongelado);
    liq.calcularPrecios();

    assertThat(liq.getPrecioConDescuento20()).isEqualByComparingTo(new BigDecimal("80.00"));
    assertThat(liq.getPrecioConDescuento30()).isEqualByComparingTo(new BigDecimal("70.00"));
    assertThat(liq.getPrecioConDescuento40()).isEqualByComparingTo(new BigDecimal("60.00"));
    assertThat(liq.getPrecioCongelado()).isEqualByComparingTo(new BigDecimal("66.00"));
    assertThat(liq.getCapitalCongelado()).isEqualByComparingTo(new BigDecimal("180.00"));
    assertThat(liq.getPotencialRecuperacion()).isEqualByComparingTo(new BigDecimal("60.00"));

    LiquidacionProducto liqNulos = new LiquidacionProducto();
    liqNulos.setProducto(new Producto());
    liqNulos.calcularPrecios();
    assertThat(liqNulos.getCapitalCongelado()).isEqualByComparingTo(BigDecimal.ZERO);
  }

  @Test
  @DisplayName("calcularResumen con lista vacia retorna todos los totales en cero")
  void resumenConListaVacia_debeRetornarCeros() {
    ResumenLiquidacion resumen = liquidacionService.calcularResumen(List.of());

    assertThat(resumen.totalCapital()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.capitalActivo()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.capitalLento()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.capitalCongelado()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.metaLiberacion()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.ratioLiquidez()).isEqualByComparingTo(BigDecimal.ZERO);
    assertThat(resumen.productosCongelados()).isZero();
    assertThat(resumen.productosLentos()).isZero();
    assertThat(resumen.productosActivos()).isZero();
  }

  @Test
  @DisplayName("calcularResumen consolida capitales, conteos, meta de liberacion y ratio por estado")
  void calcularResumen_conEstadosMixtos_debeCalcularTotalesCorrectamente() {
    LiquidacionProducto activo = crearLiquidacion(productoActivo, "ACTIVO");           // 90 * 5 = 450
    LiquidacionProducto lento = crearLiquidacion(productoLento, "LENTO");              // 18 * 7 = 126
    LiquidacionProducto congelado = crearLiquidacion(productoCongelado, "CONGELADO");  // 60 * 3 = 180

    ResumenLiquidacion resumen =
            liquidacionService.calcularResumen(List.of(activo, lento, congelado));

    // Total = 450 + 126 + 180 = 756; ratio = (180 / 756) * 100 = 23.81%
    assertThat(resumen.totalCapital()).isEqualByComparingTo(new BigDecimal("756.00"));
    assertThat(resumen.capitalActivo()).isEqualByComparingTo(new BigDecimal("450.00"));
    assertThat(resumen.capitalLento()).isEqualByComparingTo(new BigDecimal("126.00"));
    assertThat(resumen.capitalCongelado()).isEqualByComparingTo(new BigDecimal("180.00"));
    assertThat(resumen.metaLiberacion()).isEqualByComparingTo(new BigDecimal("90.00"));
    assertThat(resumen.ratioLiquidez()).isEqualByComparingTo(new BigDecimal("23.81"));
    assertThat(resumen.productosActivos()).isEqualTo(1L);
    assertThat(resumen.productosLentos()).isEqualTo(1L);
    assertThat(resumen.productosCongelados()).isEqualTo(1L);
  }

  private LiquidacionProducto crearLiquidacion(Producto producto, String estado) {
    LiquidacionProducto liq = new LiquidacionProducto();
    liq.setProducto(producto);
    liq.setEstado(estado);
    liq.calcularPrecios();
    return liq;
  }
}
