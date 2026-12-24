package com.emersondev.application.usecase.dashboard;

import com.emersondev.domain.model.Dashboard;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@RequiredArgsConstructor
@Service
@Transactional(readOnly = true)
public class ObtenerDashboardUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final VentaRepository ventaRepository;
  private final ProductoRepository productoRepository;

  public Dashboard ejecutar(String periodo) {
    String periodoNormalizado = periodo != null
            ? periodo.trim().toLowerCase(Locale.ROOT)
            : "semana";
    log.info("Calculando dashboard para periodo: {}", periodoNormalizado);

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    LocalDateTime inicioDia = ahora.toLocalDate().atStartOfDay();
    LocalDateTime inicioPeriodo = calcularInicioPeriodo(ahora, periodoNormalizado);
    Duration duracionPeriodo = Duration.between(inicioPeriodo, ahora);
    LocalDateTime inicioPeriodoAnterior = inicioPeriodo.minus(
            duracionPeriodo.isZero() ? Duration.ofDays(1) : duracionPeriodo);

    // Cargar una sola vez ventas completadas y catalogo de productos
    List<Venta> todasLasVentas = ventaRepository.findByStatus("completed");
    List<Producto> productos = productoRepository.findAll();
    Map<UUID, Producto> productosPorId = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(Producto::getId, Function.identity(), (a, b) -> a));

    List<Venta> ventasHoy = filtrarPorRangoInclusivo(todasLasVentas, inicioDia, ahora);
    List<Venta> ventasPeriodo = filtrarPorRangoInclusivo(todasLasVentas, inicioPeriodo, ahora);
    List<Venta> ventasPeriodoAnterior = filtrarPorRangoSemiAbierto(
            todasLasVentas, inicioPeriodoAnterior, inicioPeriodo);

    Dashboard dashboard = new Dashboard();

    BigDecimal ingresosHoy = calcularIngresos(ventasHoy);
    BigDecimal ingresosPeriodo = calcularIngresos(ventasPeriodo);
    BigDecimal ganancia = calcularGanancia(ventasPeriodo, productosPorId);
    BigDecimal inversion = calcularInversion(productos);

    // RESUMEN EJECUTIVO
    dashboard.setVentasHoy(ventasHoy.size());
    dashboard.setIngresosHoy(ingresosHoy);
    dashboard.setIngresosSemana(ingresosPeriodo);
    dashboard.setGananciaNeta(ganancia);
    dashboard.setInversionTotal(inversion);

    Map<String, BigDecimal> ventasPorDia = calcularVentasPorDia(ventasPeriodo);
    dashboard.setVentasPorDia(ventasPorDia);
    calcularMejorDia(ventasPorDia, dashboard);

    // ANALISIS AVANZADO
    if (ingresosPeriodo.compareTo(BigDecimal.ZERO) > 0) {
      dashboard.setMargenRentabilidad(
              ganancia.divide(ingresosPeriodo, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(2, RoundingMode.HALF_UP));
    } else {
      dashboard.setMargenRentabilidad(BigDecimal.ZERO);
    }

    if (inversion.compareTo(BigDecimal.ZERO) > 0) {
      dashboard.setRoi(
              ganancia.divide(inversion, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(2, RoundingMode.HALF_UP));
    } else {
      dashboard.setRoi(BigDecimal.ZERO);
    }

    if (!ventasPeriodo.isEmpty()) {
      dashboard.setTicketPromedio(
              ingresosPeriodo.divide(
                      BigDecimal.valueOf(ventasPeriodo.size()),
                      2, RoundingMode.HALF_UP));
    } else {
      dashboard.setTicketPromedio(BigDecimal.ZERO);
    }

    // COMPARATIVA CON PERIODO ANTERIOR
    BigDecimal ingresosAnterior = calcularIngresos(ventasPeriodoAnterior);
    dashboard.setIngresosSemanaAnterior(ingresosAnterior);

    if (ingresosAnterior.compareTo(BigDecimal.ZERO) > 0) {
      dashboard.setCrecimientoSemanal(
              ingresosPeriodo.subtract(ingresosAnterior)
                      .divide(ingresosAnterior, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(2, RoundingMode.HALF_UP));
    } else {
      dashboard.setCrecimientoSemanal(BigDecimal.ZERO);
    }

    dashboard.setTopProductos(calcularTopProductos(ventasPeriodo, productosPorId, 5));
    dashboard.setActividadReciente(obtenerActividadRecienteDesdeLista(todasLasVentas, 10));
    dashboard.setProductosRentables(obtenerProductosRentables(ventasPeriodo, productosPorId, 5));
    dashboard.setProductosStockBajo(obtenerProductosStockBajo());
    dashboard.setProyeccion(calcularProyeccion(todasLasVentas));

    // CONVERSION = completadas / total del periodo * 100
    List<Venta> todasEnPeriodo = ventaRepository.findByFecha(inicioPeriodo, ahora);
    if (!todasEnPeriodo.isEmpty()) {
      long completadasEnPeriodo = todasEnPeriodo.stream()
              .filter(Venta::estaCompletada)
              .count();
      dashboard.setConversion(
              BigDecimal.valueOf(completadasEnPeriodo)
                      .divide(BigDecimal.valueOf(todasEnPeriodo.size()), 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(1, RoundingMode.HALF_UP));
    } else {
      dashboard.setConversion(BigDecimal.ZERO);
    }

    log.info("Dashboard calculado exitosamente");
    return dashboard;
  }

  public List<Producto> obtenerProductosStockBajo() {
    return productoRepository.findByStockBajo();
  }

  public List<Venta> obtenerActividadReciente(int limite) {
    return obtenerActividadRecienteDesdeLista(
            ventaRepository.findByStatus("completed"), limite);
  }

  public List<ProductoRentable> obtenerProductosRentables(
          List<Venta> ventas, List<Producto> productos, int limite) {
    Map<UUID, Producto> productosPorId = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(Producto::getId, Function.identity(), (a, b) -> a));
    return obtenerProductosRentables(ventas, productosPorId, limite);
  }

  public ProyeccionSemana calcularProyeccion(List<Venta> todasLasVentas) {
    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    LocalDateTime inicioSemanaActual = ahora.with(DayOfWeek.MONDAY).toLocalDate().atStartOfDay();

    BigDecimal totalUltimas4 = BigDecimal.ZERO;
    long totalVentasUltimas4 = 0;
    int semanasConVentas = 0;

    for (int i = 1; i <= 4; i++) {
      LocalDateTime inicio = inicioSemanaActual.minusWeeks(i);
      LocalDateTime fin = inicio.plusWeeks(1);

      List<Venta> ventasDeEsaSemana = filtrarPorRangoSemiAbierto(todasLasVentas, inicio, fin);
      BigDecimal ingresosSemana = calcularIngresos(ventasDeEsaSemana);

      if (ingresosSemana.compareTo(BigDecimal.ZERO) > 0) {
        totalUltimas4 = totalUltimas4.add(ingresosSemana);
        totalVentasUltimas4 += ventasDeEsaSemana.size();
        semanasConVentas++;
      }
    }

    BigDecimal proyeccion = semanasConVentas > 0
            ? totalUltimas4.divide(BigDecimal.valueOf(semanasConVentas), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

    String confianza = semanasConVentas >= 3 ? "Alta"
            : semanasConVentas == 2 ? "Media" : "Baja";

    long ventasEstimadas = semanasConVentas > 0
            ? Math.round((double) totalVentasUltimas4 / semanasConVentas)
            : 0L;

    return new ProyeccionSemana(proyeccion, ventasEstimadas, confianza);
  }

  private LocalDateTime calcularInicioPeriodo(LocalDateTime ahora, String periodo) {
    return switch (periodo) {
      case "hoy" -> ahora.toLocalDate().atStartOfDay();
      case "mes" -> ahora.withDayOfMonth(1).toLocalDate().atStartOfDay();
      case "anio" -> ahora.withDayOfYear(1).toLocalDate().atStartOfDay();
      default -> ahora.with(DayOfWeek.MONDAY).toLocalDate().atStartOfDay();
    };
  }

  private List<Venta> filtrarPorRangoInclusivo(
          List<Venta> ventas, LocalDateTime desde, LocalDateTime hasta) {
    return ventas.stream()
            .filter(v -> v.getCreatedAt() != null
                    && !v.getCreatedAt().isBefore(desde)
                    && !v.getCreatedAt().isAfter(hasta))
            .toList();
  }

  private List<Venta> filtrarPorRangoSemiAbierto(
          List<Venta> ventas, LocalDateTime desde, LocalDateTime hastaExclusivo) {
    return ventas.stream()
            .filter(v -> v.getCreatedAt() != null
                    && !v.getCreatedAt().isBefore(desde)
                    && v.getCreatedAt().isBefore(hastaExclusivo))
            .toList();
  }

  private BigDecimal calcularIngresos(List<Venta> ventas) {
    return ventas.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal calcularGanancia(
          List<Venta> ventas,
          Map<UUID, Producto> productosPorId) {

    BigDecimal gananciaBruta = ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .filter(item -> item.getUnitPrice() != null && item.getQuantity() != null)
            .map(item -> {
              BigDecimal costo = resolverCostoUnitario(item, productosPorId);
              return item.getUnitPrice()
                      .subtract(costo)
                      .multiply(BigDecimal.valueOf(item.getQuantity()));
            })
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    BigDecimal descuentos = ventas.stream()
            .map(Venta::getDiscount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    return gananciaBruta.subtract(descuentos).setScale(2, RoundingMode.HALF_UP);
  }

  private BigDecimal resolverCostoUnitario(
          VentaItem item,
          Map<UUID, Producto> productosPorId) {
    if (item.getUnitCost() != null) {
      return item.getUnitCost();
    }
    if (item.getProductId() != null) {
      Producto p = productosPorId.get(item.getProductId());
      if (p != null && p.getCost() != null) {
        return p.getCost();
      }
    }
    return BigDecimal.ZERO;
  }

  private BigDecimal calcularInversion(List<Producto> productos) {
    return productos.stream()
            .filter(Producto::estaActivo)
            .filter(p -> p.getCost() != null && p.getStock() != null && p.getStock() > 0)
            .map(p -> p.getCost().multiply(BigDecimal.valueOf(p.getStock())))
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
  }

  private void calcularMejorDia(Map<String, BigDecimal> ingresosPorDia, Dashboard dashboard) {
    ingresosPorDia.entrySet().stream()
            .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) > 0)
            .max(Map.Entry.comparingByValue())
            .ifPresentOrElse(
                    entry -> {
                      dashboard.setMejorDiaSemana(entry.getKey());
                      dashboard.setIngresosMejorDia(entry.getValue());
                    },
                    () -> {
                      dashboard.setMejorDiaSemana("Sin ventas");
                      dashboard.setIngresosMejorDia(BigDecimal.ZERO);
                    });
  }

  private Map<String, BigDecimal> calcularVentasPorDia(List<Venta> ventas) {
    Map<String, BigDecimal> resultado = new LinkedHashMap<>();
    resultado.put("Lunes", BigDecimal.ZERO);
    resultado.put("Martes", BigDecimal.ZERO);
    resultado.put("Miércoles", BigDecimal.ZERO);
    resultado.put("Jueves", BigDecimal.ZERO);
    resultado.put("Viernes", BigDecimal.ZERO);
    resultado.put("Sábado", BigDecimal.ZERO);
    resultado.put("Domingo", BigDecimal.ZERO);

    ventas.forEach(venta -> {
      if (venta.getCreatedAt() != null) {
        String dia = nombreDiaSemana(venta.getCreatedAt().getDayOfWeek());
        resultado.merge(
                dia,
                venta.getTotal() != null ? venta.getTotal() : BigDecimal.ZERO,
                BigDecimal::add);
      }
    });

    return resultado;
  }

  private String nombreDiaSemana(DayOfWeek dayOfWeek) {
    return switch (dayOfWeek) {
      case MONDAY -> "Lunes";
      case TUESDAY -> "Martes";
      case WEDNESDAY -> "Miércoles";
      case THURSDAY -> "Jueves";
      case FRIDAY -> "Viernes";
      case SATURDAY -> "Sábado";
      case SUNDAY -> "Domingo";
    };
  }

  private List<Dashboard.TopProducto> calcularTopProductos(
          List<Venta> ventas,
          Map<UUID, Producto> productosPorId,
          int limite) {

    Map<UUID, ProductoAcumulado> stats = acumularPorProducto(ventas);

    return stats.entrySet().stream()
            .map(entry -> {
              UUID productId = entry.getKey();
              ProductoAcumulado acc = entry.getValue();
              Producto producto = productosPorId.get(productId);
              String nombre = producto != null && producto.getName() != null
                      ? producto.getName()
                      : acc.nombreFallback;
              String categoria = producto != null && producto.getCategoria() != null
                      ? producto.getCategoria()
                      : "";
              return new Dashboard.TopProducto(
                      nombre,
                      categoria,
                      acc.unidades,
                      acc.ingresos.setScale(2, RoundingMode.HALF_UP));
            })
            .sorted(Comparator.comparing(Dashboard.TopProducto::ingresos).reversed())
            .limit(limite)
            .toList();
  }

  private List<ProductoRentable> obtenerProductosRentables(
          List<Venta> ventas,
          Map<UUID, Producto> productosPorId,
          int limite) {

    Map<UUID, ProductoAcumulado> stats = acumularPorProducto(ventas);

    return stats.entrySet().stream()
            .map(entry -> {
              UUID id = entry.getKey();
              ProductoAcumulado acc = entry.getValue();
              Producto producto = productosPorId.get(id);

              BigDecimal ingresos = acc.ingresos.setScale(2, RoundingMode.HALF_UP);
              BigDecimal costoTotal = acc.costoTotal.compareTo(BigDecimal.ZERO) > 0
                      ? acc.costoTotal
                      : (producto != null && producto.getCost() != null
                      ? producto.getCost().multiply(BigDecimal.valueOf(acc.unidades))
                      : BigDecimal.ZERO);

              BigDecimal gananciaGenerada = ingresos.subtract(costoTotal)
                      .setScale(2, RoundingMode.HALF_UP);

              BigDecimal margen = ingresos.compareTo(BigDecimal.ZERO) > 0
                      ? gananciaGenerada.divide(ingresos, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(1, RoundingMode.HALF_UP)
                      : BigDecimal.ZERO;

              String nombre = producto != null && producto.getName() != null
                      ? producto.getName()
                      : acc.nombreFallback;
              String categoria = producto != null && producto.getCategoria() != null
                      ? producto.getCategoria()
                      : "";

              return new ProductoRentable(
                      nombre,
                      categoria,
                      acc.unidades,
                      ingresos,
                      margen,
                      gananciaGenerada);
            })
            .sorted(Comparator.comparing(ProductoRentable::margen).reversed())
            .limit(limite)
            .toList();
  }

  private Map<UUID, ProductoAcumulado> acumularPorProducto(List<Venta> ventas) {
    Map<UUID, ProductoAcumulado> stats = new HashMap<>();

    ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .filter(item -> item.getProductId() != null)
            .forEach(item -> {
              int qty = item.getQuantity() != null ? item.getQuantity() : 0;
              BigDecimal subtotal = item.getSubtotal() != null ? item.getSubtotal() : BigDecimal.ZERO;
              BigDecimal costoItem = item.getUnitCost() != null
                      ? item.getUnitCost().multiply(BigDecimal.valueOf(qty))
                      : BigDecimal.ZERO;

              stats.compute(item.getProductId(), (k, acc) -> {
                if (acc == null) {
                  acc = new ProductoAcumulado(
                          item.getProductName() != null ? item.getProductName() : "Desconocido");
                }
                acc.unidades += qty;
                acc.ingresos = acc.ingresos.add(subtotal);
                acc.costoTotal = acc.costoTotal.add(costoItem);
                return acc;
              });
            });

    return stats;
  }

  private List<Venta> obtenerActividadRecienteDesdeLista(List<Venta> ventas, int limite) {
    return ventas.stream()
            .sorted(Comparator.comparing(
                    Venta::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())))
            .limit(limite)
            .toList();
  }

  private static final class ProductoAcumulado {
    final String nombreFallback;
    int unidades = 0;
    BigDecimal ingresos = BigDecimal.ZERO;
    BigDecimal costoTotal = BigDecimal.ZERO;

    ProductoAcumulado(String nombreFallback) {
      this.nombreFallback = nombreFallback;
    }
  }

  public record ProductoRentable(
          String nombre,
          String categoria,
          Integer unidadesVendidas,
          BigDecimal ingresos,
          BigDecimal margen,
          BigDecimal gananciaGenerada) {
  }

  public record ProyeccionSemana(
          BigDecimal ingresosEstimados,
          Long ventasEstimadas,
          String confianza) {
  }
}
