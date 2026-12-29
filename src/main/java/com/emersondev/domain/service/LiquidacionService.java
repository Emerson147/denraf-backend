package com.emersondev.domain.service;

import com.emersondev.domain.model.EstadoLiquidacion;
import com.emersondev.domain.model.LiquidacionProducto;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.ProductoVentaResumen;
import com.emersondev.domain.model.ResumenLiquidacion;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VentaRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public class LiquidacionService {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final double FERIAS_EN_30_DIAS = 8.0;

  private final ProductoRepository productoRepository;
  private final VentaRepository ventaRepository;
  private final Clock clock;

  public LiquidacionService(
          ProductoRepository productoRepository,
          VentaRepository ventaRepository) {
    this(productoRepository, ventaRepository, Clock.system(ZONA_PERU));
  }

  public LiquidacionService(
          ProductoRepository productoRepository,
          VentaRepository ventaRepository,
          Clock clock) {
    this.productoRepository = productoRepository;
    this.ventaRepository = ventaRepository;
    this.clock = clock;
  }

  public List<LiquidacionProducto> calcularLiquidacion() {
    List<Producto> productos = productoRepository.findByStatus("active").stream()
            .filter(p -> p.getStock() != null && p.getStock() > 0)
            .toList();
    if (productos.isEmpty()) {
      return List.of();
    }

    LocalDateTime ahora = LocalDateTime.now(clock);
    LocalDateTime hace30Dias = ahora.minusDays(30);

    // Una sola consulta agregada reemplaza el escaneo completo 2 * N sobre ventas
    Map<UUID, ProductoVentaResumen> resumenPorProducto = ventaRepository
            .findResumenVentasPorProducto(hace30Dias)
            .stream()
            .filter(r -> r.productId() != null)
            .collect(Collectors.toMap(
                    ProductoVentaResumen::productId,
                    Function.identity(),
                    (a, b) -> a));

    return productos.stream()
            .map(producto -> procesarProducto(producto, resumenPorProducto.get(producto.getId()), ahora))
            .sorted(Comparator.comparingInt(LiquidacionProducto::getFeriasSinVender).reversed())
            .toList();
  }

  private LiquidacionProducto procesarProducto(
          Producto producto,
          ProductoVentaResumen resumen,
          LocalDateTime ahora) {

    LiquidacionProducto liquidacion = new LiquidacionProducto();
    liquidacion.setProducto(producto);

    LocalDateTime referencia = (resumen != null && resumen.ultimaVenta() != null)
            ? resumen.ultimaVenta()
            : producto.getCreatedAt();

    int dias = referencia != null
            ? (int) Math.max(0L, ChronoUnit.DAYS.between(referencia, ahora))
            : 0;
    int ferias = calcularFeriasSinVender(dias);

    liquidacion.setDiasSinVender(dias);
    liquidacion.setFeriasSinVender(ferias);

    long unidadesUltimos30Dias = resumen != null ? resumen.unidadesUltimos30Dias() : 0L;
    liquidacion.setRotacionPorFeria(unidadesUltimos30Dias / FERIAS_EN_30_DIAS);

    liquidacion.calcularPrecios();
    liquidacion.setEstado(EstadoLiquidacion.desdeFerias(ferias).name());

    return liquidacion;
  }

  // Cuenta jueves y domingos reales transcurridos (dias de feria de DenRaf)
  int calcularFeriasSinVender(int diasSinVender) {
    if (diasSinVender <= 0) {
      return 0;
    }

    LocalDate hasta = LocalDate.now(clock);
    LocalDate desde = hasta.minusDays(diasSinVender);
    int ferias = 0;

    LocalDate fecha = desde;
    while (!fecha.isAfter(hasta)) {
      DayOfWeek dia = fecha.getDayOfWeek();
      if (dia == DayOfWeek.THURSDAY || dia == DayOfWeek.SUNDAY) {
        ferias++;
      }
      fecha = fecha.plusDays(1);
    }

    return ferias;
  }

  public ResumenLiquidacion calcularResumen(List<LiquidacionProducto> liquidaciones) {
    BigDecimal totalCapital = liquidaciones.stream()
            .map(LiquidacionProducto::getCapitalCongelado)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal capitalCongelado = sumarPorEstado(liquidaciones, EstadoLiquidacion.CONGELADO);
    BigDecimal capitalLento = sumarPorEstado(liquidaciones, EstadoLiquidacion.LENTO);
    BigDecimal capitalActivo = sumarPorEstado(liquidaciones, EstadoLiquidacion.ACTIVO);

    BigDecimal metaLiberacion = capitalCongelado
            .multiply(new BigDecimal("0.50"))
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal ratioLiquidez = totalCapital.compareTo(BigDecimal.ZERO) > 0
            ? capitalCongelado
            .divide(totalCapital, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100))
            .setScale(2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

    long productosCongelados = contarPorEstado(liquidaciones, EstadoLiquidacion.CONGELADO);
    long productosLentos = contarPorEstado(liquidaciones, EstadoLiquidacion.LENTO);
    long productosActivos = contarPorEstado(liquidaciones, EstadoLiquidacion.ACTIVO);

    return new ResumenLiquidacion(
            totalCapital,
            capitalActivo,
            capitalLento,
            capitalCongelado,
            metaLiberacion,
            ratioLiquidez,
            productosCongelados,
            productosLentos,
            productosActivos
    );
  }

  private BigDecimal sumarPorEstado(
          List<LiquidacionProducto> liquidaciones,
          EstadoLiquidacion estado) {
    return liquidaciones.stream()
            .filter(l -> estado.name().equals(l.getEstado()))
            .map(LiquidacionProducto::getCapitalCongelado)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
  }

  private long contarPorEstado(
          List<LiquidacionProducto> liquidaciones,
          EstadoLiquidacion estado) {
    return liquidaciones.stream()
            .filter(l -> estado.name().equals(l.getEstado()))
            .count();
  }
}
