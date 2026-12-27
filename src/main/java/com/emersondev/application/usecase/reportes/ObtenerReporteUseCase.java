package com.emersondev.application.usecase.reportes;

import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.ReporteVentas;
import com.emersondev.domain.model.ReporteVentas.ProductoABC;
import com.emersondev.domain.model.ReporteVentas.ProductoReporte;
import com.emersondev.domain.model.ReporteVentas.VendedorReporte;
import com.emersondev.domain.model.ReporteVentas.VentaPorHora;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerReporteUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final VentaRepository ventaRepository;
  private final ProductoRepository productoRepository;

  public ReporteVentas ejecutar(
          LocalDateTime desde,
          LocalDateTime hasta,
          String periodo) {

    if (desde == null || hasta == null) {
      throw new IllegalArgumentException("Las fechas desde y hasta son obligatorias");
    }

    log.info("Generando reporte desde {} hasta {}", desde, hasta);

    // Una sola consulta de ventas completadas reutilizada en todo el reporte
    List<Venta> todasCompletadas = ventaRepository.findByStatus("completed");

    List<Venta> ventas = todasCompletadas.stream()
            .filter(v -> v.getCreatedAt() != null
                    && !v.getCreatedAt().isBefore(desde)
                    && !v.getCreatedAt().isAfter(hasta))
            .toList();

    List<Producto> productos = productoRepository.findAll();

    Map<UUID, BigDecimal> costos = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(
                    Producto::getId,
                    p -> p.getCost() != null ? p.getCost() : BigDecimal.ZERO,
                    (a, b) -> a));

    Map<UUID, String> categorias = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(
                    Producto::getId,
                    p -> p.getCategoria() != null ? p.getCategoria() : "Sin categoría",
                    (a, b) -> a));

    ReporteVentas reporte = new ReporteVentas();
    reporte.setDesde(desde);
    reporte.setHasta(hasta);
    reporte.setPeriodo(periodo);

    // RESUMEN EJECUTIVO
    calcularResumen(reporte, ventas, todasCompletadas, costos);

    // METRICAS OPERATIVAS (descuentos, anuladas, metodos de pago y mapa horario)
    calcularDetalleOperativo(reporte, ventas, desde, hasta);

    // VENTAS POR DIA
    reporte.setVentasPorDia(calcularVentasPorDia(ventas));

    // FERIAS VS TIENDA
    calcularFeriasVsTienda(reporte, ventas, costos);

    // TOP PRODUCTOS y ANALISIS ABC calculados una sola vez con precision BigDecimal
    List<ProductoReporte> todosLosProductos = calcularProductosAgregados(ventas, costos, categorias);
    reporte.setTopProductos(todosLosProductos.stream().limit(10).toList());
    calcularABC(reporte, todosLosProductos);

    // DISTRIBUCION POR CATEGORIA
    reporte.setVentasPorCategoria(calcularPorCategoria(ventas, categorias));

    // VENTAS POR VENDEDOR
    reporte.setVentasPorVendedor(calcularPorVendedor(ventas));

    reporte.setNombreFeriaJueves("Acobamba");
    reporte.setNombreFeriaDomingo("Paucara");

    // TENDENCIA FERIAS (promedio movil de las ultimas 4 ferias reales por fecha)
    calcularTendenciaFerias(reporte, todasCompletadas);

    log.info("Reporte generado con {} ventas", ventas.size());
    return reporte;
  }

  private void calcularResumen(
          ReporteVentas reporte,
          List<Venta> ventas,
          List<Venta> todasCompletadas,
          Map<UUID, BigDecimal> costos) {

    BigDecimal ingresos = ventas.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal ganancia = calcularGananciaTotal(ventas, costos);

    int unidades = ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .mapToInt(item -> item.getQuantity() != null ? item.getQuantity() : 0)
            .sum();

    BigDecimal ticket = ventas.isEmpty()
            ? BigDecimal.ZERO
            : ingresos.divide(BigDecimal.valueOf(ventas.size()), 2, RoundingMode.HALF_UP);

    reporte.setIngresosTotales(ingresos);
    reporte.setGananciaNeta(ganancia);
    reporte.setProductosVendidos(unidades);
    reporte.setTotalVentas(ventas.size());
    reporte.setTicketPromedio(ticket);

    // Comparacion contra un periodo anterior de igual duracion
    Duration duracion = Duration.between(reporte.getDesde(), reporte.getHasta());
    if (duracion.isZero() || duracion.isNegative()) {
      duracion = Duration.ofDays(7);
    }
    LocalDateTime inicioAnterior = reporte.getDesde().minus(duracion);
    LocalDateTime finAnterior = reporte.getDesde();

    BigDecimal ingresosPeriodoAnterior = todasCompletadas.stream()
            .filter(v -> v.getCreatedAt() != null
                    && !v.getCreatedAt().isBefore(inicioAnterior)
                    && v.getCreatedAt().isBefore(finAnterior))
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    if (ingresosPeriodoAnterior.compareTo(BigDecimal.ZERO) > 0) {
      BigDecimal crecimiento = ingresos
              .subtract(ingresosPeriodoAnterior)
              .divide(ingresosPeriodoAnterior, 4, RoundingMode.HALF_UP)
              .multiply(BigDecimal.valueOf(100))
              .setScale(1, RoundingMode.HALF_UP);
      reporte.setCrecimientoSemanal(crecimiento);
    } else {
      reporte.setCrecimientoSemanal(BigDecimal.ZERO);
    }
  }

  private void calcularFeriasVsTienda(
          ReporteVentas reporte,
          List<Venta> ventas,
          Map<UUID, BigDecimal> costos) {

    List<Venta> ventasFerias = ventas.stream()
            .filter(v -> v.getCreatedAt() != null)
            .filter(v -> {
              DayOfWeek dia = v.getCreatedAt().getDayOfWeek();
              return dia == DayOfWeek.THURSDAY || dia == DayOfWeek.SUNDAY;
            }).toList();

    List<Venta> ventasTienda = ventas.stream()
            .filter(v -> v.getCreatedAt() != null)
            .filter(v -> {
              DayOfWeek dia = v.getCreatedAt().getDayOfWeek();
              return dia != DayOfWeek.THURSDAY && dia != DayOfWeek.SUNDAY;
            }).toList();

    BigDecimal ingresosFerias = ventasFerias.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    BigDecimal ingresosTienda = ventasTienda.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);

    reporte.setVentasFerias(ingresosFerias);
    reporte.setGananciaFerias(calcularGananciaTotal(ventasFerias, costos));
    reporte.setVentasTienda(ingresosTienda);
    reporte.setGananciaTienda(calcularGananciaTotal(ventasTienda, costos));

    Map<String, BigDecimal> ingresosPorFeria = new LinkedHashMap<>();
    ingresosPorFeria.put("Jueves", BigDecimal.ZERO);
    ingresosPorFeria.put("Domingo", BigDecimal.ZERO);

    ventasFerias.forEach(v -> {
      String dia = v.getCreatedAt().getDayOfWeek() == DayOfWeek.THURSDAY ? "Jueves" : "Domingo";
      ingresosPorFeria.merge(
              dia,
              v.getTotal() != null ? v.getTotal() : BigDecimal.ZERO,
              BigDecimal::add);
    });

    reporte.setIngresosFeriaJueves(ingresosPorFeria.get("Jueves").setScale(2, RoundingMode.HALF_UP));
    reporte.setIngresosFeriaDomingo(ingresosPorFeria.get("Domingo").setScale(2, RoundingMode.HALF_UP));

    ingresosPorFeria.entrySet().stream()
            .filter(e -> e.getValue().compareTo(BigDecimal.ZERO) > 0)
            .max(Map.Entry.comparingByValue())
            .ifPresentOrElse(
                    e -> {
                      reporte.setMejorFeria(e.getKey());
                      reporte.setIngresosMejorFeria(e.getValue().setScale(2, RoundingMode.HALF_UP));
                    },
                    () -> {
                      reporte.setMejorFeria("Sin ventas en ferias");
                      reporte.setIngresosMejorFeria(BigDecimal.ZERO);
                    });
  }

  private List<ProductoReporte> calcularProductosAgregados(
          List<Venta> ventas,
          Map<UUID, BigDecimal> costos,
          Map<UUID, String> categorias) {

    Map<UUID, ProductoAcumulado> stats = new HashMap<>();

    ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .filter(item -> item.getProductId() != null)
            .forEach(item -> {
              int qty = item.getQuantity() != null ? item.getQuantity() : 0;
              BigDecimal subtotal = item.getSubtotal() != null ? item.getSubtotal() : BigDecimal.ZERO;
              BigDecimal unitCost = item.getUnitCost() != null
                      ? item.getUnitCost()
                      : costos.getOrDefault(item.getProductId(), BigDecimal.ZERO);
              BigDecimal costoLinea = unitCost.multiply(BigDecimal.valueOf(qty));

              stats.compute(item.getProductId(), (k, acc) -> {
                if (acc == null) {
                  acc = new ProductoAcumulado(
                          item.getProductName() != null ? item.getProductName() : "Desconocido");
                }
                acc.unidades += qty;
                acc.ingresos = acc.ingresos.add(subtotal);
                acc.costoTotal = acc.costoTotal.add(costoLinea);
                return acc;
              });
            });

    return stats.entrySet().stream()
            .map(entry -> {
              UUID id = entry.getKey();
              ProductoAcumulado acc = entry.getValue();
              BigDecimal ingresos = acc.ingresos.setScale(2, RoundingMode.HALF_UP);

              BigDecimal margen = ingresos.compareTo(BigDecimal.ZERO) > 0
                      ? ingresos.subtract(acc.costoTotal)
                      .divide(ingresos, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(1, RoundingMode.HALF_UP)
                      : BigDecimal.ZERO;

              return new ProductoReporte(
                      acc.nombre,
                      categorias.getOrDefault(id, ""),
                      acc.unidades,
                      ingresos,
                      margen);
            })
            .sorted(Comparator.comparing(ProductoReporte::ingresos).reversed())
            .toList();
  }

  private Map<String, BigDecimal> calcularPorCategoria(
          List<Venta> ventas,
          Map<UUID, String> categorias) {

    Map<String, BigDecimal> resultado = new LinkedHashMap<>();

    ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .forEach(item -> {
              String cat = item.getProductId() != null
                      ? categorias.getOrDefault(item.getProductId(), "Sin categoría")
                      : "Sin categoría";
              resultado.merge(
                      cat,
                      item.getSubtotal() != null ? item.getSubtotal() : BigDecimal.ZERO,
                      BigDecimal::add);
            });

    return resultado.entrySet().stream()
            .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
            .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().setScale(2, RoundingMode.HALF_UP),
                    (a, b) -> a,
                    LinkedHashMap::new));
  }

  private List<VendedorReporte> calcularPorVendedor(List<Venta> ventas) {
    BigDecimal totalGeneral = ventas.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    Map<String, List<Venta>> porVendedor = ventas.stream()
            .collect(Collectors.groupingBy(v ->
                    v.getCreatedBy() != null && !v.getCreatedBy().isBlank()
                            ? v.getCreatedBy()
                            : "Sin asignar"));

    return porVendedor.entrySet().stream()
            .map(entry -> {
              List<Venta> ventasVendedor = entry.getValue();
              BigDecimal ingresos = ventasVendedor.stream()
                      .map(Venta::getTotal)
                      .filter(Objects::nonNull)
                      .reduce(BigDecimal.ZERO, BigDecimal::add)
                      .setScale(2, RoundingMode.HALF_UP);

              BigDecimal ticket = ventasVendedor.isEmpty()
                      ? BigDecimal.ZERO
                      : ingresos.divide(
                      BigDecimal.valueOf(ventasVendedor.size()),
                      2, RoundingMode.HALF_UP);

              double participacion = totalGeneral.compareTo(BigDecimal.ZERO) > 0
                      ? ingresos.divide(totalGeneral, 4, RoundingMode.HALF_UP)
                      .multiply(BigDecimal.valueOf(100))
                      .setScale(1, RoundingMode.HALF_UP)
                      .doubleValue()
                      : 0.0;

              return new VendedorReporte(
                      entry.getKey(),
                      ventasVendedor.size(),
                      ingresos,
                      ticket,
                      participacion);
            })
            .sorted(Comparator.comparing(VendedorReporte::totalIngresos).reversed())
            .toList();
  }

  private void calcularABC(ReporteVentas reporte, List<ProductoReporte> todos) {
    BigDecimal totalIngresos = todos.stream()
            .map(ProductoReporte::ingresos)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    if (totalIngresos.compareTo(BigDecimal.ZERO) == 0) {
      reporte.setProductosA(List.of());
      reporte.setProductosB(List.of());
      reporte.setProductosC(List.of());
      return;
    }

    List<ProductoABC> productosABC = new ArrayList<>();
    BigDecimal acumulado = BigDecimal.ZERO;

    for (ProductoReporte p : todos) {
      double porcentaje = p.ingresos()
              .divide(totalIngresos, 4, RoundingMode.HALF_UP)
              .multiply(BigDecimal.valueOf(100))
              .setScale(1, RoundingMode.HALF_UP)
              .doubleValue();

      double porcentajeAcumuladoAntes = acumulado
              .divide(totalIngresos, 4, RoundingMode.HALF_UP)
              .multiply(BigDecimal.valueOf(100))
              .doubleValue();

      String clasificacion;
      if (porcentajeAcumuladoAntes < 80) {
        clasificacion = "A";
      } else if (porcentajeAcumuladoAntes < 95) {
        clasificacion = "B";
      } else {
        clasificacion = "C";
      }

      acumulado = acumulado.add(p.ingresos());

      productosABC.add(new ProductoABC(
              p.nombre(),
              p.categoria(),
              p.unidadesVendidas(),
              p.ingresos(),
              porcentaje,
              clasificacion));
    }

    reporte.setProductosA(productosABC.stream()
            .filter(p -> "A".equals(p.clasificacion())).toList());
    reporte.setProductosB(productosABC.stream()
            .filter(p -> "B".equals(p.clasificacion())).toList());
    reporte.setProductosC(productosABC.stream()
            .filter(p -> "C".equals(p.clasificacion())).toList());
  }

  private void calcularTendenciaFerias(
          ReporteVentas reporte,
          List<Venta> todasLasVentas) {

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);

    List<BigDecimal> sesionesJueves = obtenerSesionesFeria(todasLasVentas, DayOfWeek.THURSDAY, 4);
    List<BigDecimal> sesionesDomingo = obtenerSesionesFeria(todasLasVentas, DayOfWeek.SUNDAY, 4);

    BigDecimal promedioJueves = promediarSesiones(sesionesJueves);
    BigDecimal promedioDomingo = promediarSesiones(sesionesDomingo);

    String tendenciaJueves = evaluarTendenciaSesiones(sesionesJueves);
    String tendenciaDomingo = evaluarTendenciaSesiones(sesionesDomingo);

    reporte.setPromedioMovilJueves(promedioJueves);
    reporte.setPromedioMovilDomingo(promedioDomingo);
    reporte.setTendenciaJueves(tendenciaJueves);
    reporte.setTendenciaDomingo(tendenciaDomingo);

    DayOfWeek hoy = ahora.getDayOfWeek();
    boolean proximaEsJueves = hoy == DayOfWeek.SUNDAY
            || hoy == DayOfWeek.MONDAY
            || hoy == DayOfWeek.TUESDAY
            || hoy == DayOfWeek.WEDNESDAY;

    if (proximaEsJueves) {
      reporte.setProximaFeria("Jueves");
      reporte.setPrediccionProximaFeria(promedioJueves);
      reporte.setTendenciaProximaFeria(tendenciaJueves);
      reporte.setConfianzaProximaFeria(evaluarConfianzaSesiones(sesionesJueves.size()));
    } else {
      reporte.setProximaFeria("Domingo");
      reporte.setPrediccionProximaFeria(promedioDomingo);
      reporte.setTendenciaProximaFeria(tendenciaDomingo);
      reporte.setConfianzaProximaFeria(evaluarConfianzaSesiones(sesionesDomingo.size()));
    }
  }

  // Ordena por FECHA descendente (las N ferias mas recientes, no las de mayor monto historico)
  BigDecimal calcularPromedioFeria(List<Venta> ventas, DayOfWeek dia, int ultimas) {
    return promediarSesiones(obtenerSesionesFeria(ventas, dia, ultimas));
  }

  private List<BigDecimal> obtenerSesionesFeria(List<Venta> ventas, DayOfWeek dia, int ultimas) {
    Map<LocalDate, BigDecimal> ventasPorFeria = new HashMap<>();

    ventas.stream()
            .filter(v -> v.getCreatedAt() != null
                    && v.getCreatedAt().getDayOfWeek() == dia)
            .forEach(v -> {
              LocalDate fechaFeria = v.getCreatedAt().toLocalDate();
              ventasPorFeria.merge(
                      fechaFeria,
                      v.getTotal() != null ? v.getTotal() : BigDecimal.ZERO,
                      BigDecimal::add);
            });

    return ventasPorFeria.entrySet().stream()
            .sorted(Map.Entry.<LocalDate, BigDecimal>comparingByKey().reversed())
            .limit(ultimas)
            .map(Map.Entry::getValue)
            .toList();
  }

  private BigDecimal promediarSesiones(List<BigDecimal> sesiones) {
    if (sesiones.isEmpty()) {
      return BigDecimal.ZERO;
    }
    BigDecimal suma = sesiones.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    return suma.divide(BigDecimal.valueOf(sesiones.size()), 2, RoundingMode.HALF_UP);
  }

  private String evaluarTendenciaSesiones(List<BigDecimal> sesionesRecientesPrimero) {
    if (sesionesRecientesPrimero.size() < 2) {
      return "Estable";
    }
    int mitad = Math.max(1, sesionesRecientesPrimero.size() / 2);
    BigDecimal promedioReciente = promediarSesiones(sesionesRecientesPrimero.subList(0, mitad));
    BigDecimal promedioAnterior = promediarSesiones(
            sesionesRecientesPrimero.subList(mitad, sesionesRecientesPrimero.size()));

    if (promedioAnterior.compareTo(BigDecimal.ZERO) <= 0) {
      return promedioReciente.compareTo(BigDecimal.ZERO) > 0 ? "Creciente" : "Estable";
    }

    BigDecimal variacion = promedioReciente
            .subtract(promedioAnterior)
            .divide(promedioAnterior, 4, RoundingMode.HALF_UP);

    if (variacion.compareTo(new BigDecimal("0.08")) >= 0) {
      return "Creciente";
    }
    if (variacion.compareTo(new BigDecimal("-0.08")) <= 0) {
      return "Descendente";
    }
    return "Estable";
  }

  private String evaluarConfianzaSesiones(int cantidadSesiones) {
    if (cantidadSesiones >= 4) {
      return "Alta";
    }
    if (cantidadSesiones >= 2) {
      return "Media";
    }
    return "Baja";
  }

  private void calcularDetalleOperativo(
          ReporteVentas reporte,
          List<Venta> ventasCompletadas,
          LocalDateTime desde,
          LocalDateTime hasta) {

    BigDecimal totalDescuentos = ventasCompletadas.stream()
            .map(Venta::getDiscount)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    reporte.setTotalDescuentos(totalDescuentos);

    List<Venta> anuladas = ventaRepository.findByStatusAndFecha("cancelled", desde, hasta);
    if (anuladas == null) {
      anuladas = List.of();
    }
    BigDecimal montoAnuladas = anuladas.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(2, RoundingMode.HALF_UP);
    reporte.setVentasAnuladas(anuladas.size());
    reporte.setMontoAnuladas(montoAnuladas);

    Map<String, BigDecimal> porMetodo = new LinkedHashMap<>();
    for (Venta v : ventasCompletadas) {
      String metodo = (v.getPaymentMethod() != null && !v.getPaymentMethod().isBlank())
              ? v.getPaymentMethod().trim().toLowerCase(Locale.ROOT)
              : "otros";
      BigDecimal monto = v.getTotal() != null ? v.getTotal() : BigDecimal.ZERO;
      porMetodo.merge(metodo, monto, BigDecimal::add);
    }

    Map<String, BigDecimal> metodosOrdenados = porMetodo.entrySet().stream()
            .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed())
            .collect(Collectors.toMap(
                    Map.Entry::getKey,
                    e -> e.getValue().setScale(2, RoundingMode.HALF_UP),
                    (a, b) -> a,
                    LinkedHashMap::new));
    reporte.setVentasPorMetodoPago(metodosOrdenados);

    Map<String, HoraAcumulada> porHora = new LinkedHashMap<>();
    for (Venta v : ventasCompletadas) {
      if (v.getCreatedAt() == null) {
        continue;
      }
      DayOfWeek dayOfWeek = v.getCreatedAt().getDayOfWeek();
      int hora = v.getCreatedAt().getHour();
      String key = dayOfWeek.getValue() + "-" + hora;
      BigDecimal monto = v.getTotal() != null ? v.getTotal() : BigDecimal.ZERO;

      porHora.compute(key, (k, acc) -> {
        if (acc == null) {
          acc = new HoraAcumulada(nombreDiaSemana(dayOfWeek), dayOfWeek.getValue(), hora);
        }
        acc.cantidad += 1;
        acc.ingresos = acc.ingresos.add(monto);
        return acc;
      });
    }

    List<VentaPorHora> ventasPorHora = porHora.values().stream()
            .sorted(Comparator.comparingInt((HoraAcumulada h) -> h.diaOrden)
                    .thenComparingInt(h -> h.hora))
            .map(h -> new VentaPorHora(
                    h.diaSemana,
                    h.hora,
                    h.cantidad,
                    h.ingresos.setScale(2, RoundingMode.HALF_UP)))
            .toList();
    reporte.setVentasPorHora(ventasPorHora);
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

    ventas.forEach(v -> {
      if (v.getCreatedAt() != null) {
        String dia = nombreDiaSemana(v.getCreatedAt().getDayOfWeek());
        resultado.merge(
                dia,
                v.getTotal() != null ? v.getTotal() : BigDecimal.ZERO,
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

  private BigDecimal calcularGananciaTotal(
          List<Venta> ventas,
          Map<UUID, BigDecimal> costos) {

    BigDecimal gananciaBruta = ventas.stream()
            .filter(v -> v.getItems() != null)
            .flatMap(v -> v.getItems().stream())
            .filter(item -> item.getUnitPrice() != null && item.getQuantity() != null)
            .map(item -> {
              BigDecimal costo = item.getUnitCost() != null
                      ? item.getUnitCost()
                      : (item.getProductId() != null
                      ? costos.getOrDefault(item.getProductId(), BigDecimal.ZERO)
                      : BigDecimal.ZERO);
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

  private static final class ProductoAcumulado {
    final String nombre;
    int unidades = 0;
    BigDecimal ingresos = BigDecimal.ZERO;
    BigDecimal costoTotal = BigDecimal.ZERO;

    ProductoAcumulado(String nombre) {
      this.nombre = nombre;
    }
  }

  private static final class HoraAcumulada {
    final String diaSemana;
    final int diaOrden;
    final int hora;
    int cantidad = 0;
    BigDecimal ingresos = BigDecimal.ZERO;

    HoraAcumulada(String diaSemana, int diaOrden, int hora) {
      this.diaSemana = diaSemana;
      this.diaOrden = diaOrden;
      this.hora = hora;
    }
  }
}
