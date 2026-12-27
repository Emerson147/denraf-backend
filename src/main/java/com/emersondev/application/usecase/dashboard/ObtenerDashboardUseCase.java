package com.emersondev.application.usecase.dashboard;

import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.Dashboard;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ConfiguracionRepository;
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
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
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
  private static final Locale LOCALE_PE = Locale.forLanguageTag("es-PE");
  private static final DateTimeFormatter DIA_MES_FMT = DateTimeFormatter.ofPattern("dd/MM");
  private static final DateTimeFormatter MES_ANIO_FMT = DateTimeFormatter.ofPattern("MMM yy", LOCALE_PE);
  private static final int DEFAULT_LOW_STOCK_THRESHOLD = 5;

  private final VentaRepository ventaRepository;
  private final ProductoRepository productoRepository;
  private final ConfiguracionRepository configuracionRepository;

  public Dashboard ejecutar(String periodo) {
    return ejecutar(periodo, null, null);
  }

  public Dashboard ejecutar(String periodo, LocalDate fechaInicio, LocalDate fechaFin) {
    String periodoNormalizado = periodo != null
            ? periodo.trim().toLowerCase(Locale.ROOT)
            : "semana";
    log.info("Calculando dashboard para periodo: {} ({} -> {})", periodoNormalizado, fechaInicio, fechaFin);

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    LocalDateTime inicioDia = ahora.toLocalDate().atStartOfDay();

    LocalDateTime inicioPeriodo;
    LocalDateTime finPeriodo;
    if ("custom".equals(periodoNormalizado) && fechaInicio != null && fechaFin != null) {
      LocalDate desdeFecha = fechaInicio.isAfter(fechaFin) ? fechaFin : fechaInicio;
      LocalDate hastaFecha = fechaInicio.isAfter(fechaFin) ? fechaInicio : fechaFin;
      inicioPeriodo = desdeFecha.atStartOfDay();
      finPeriodo = hastaFecha.atTime(LocalTime.of(23, 59, 59));
    } else {
      inicioPeriodo = calcularInicioPeriodo(ahora, periodoNormalizado);
      finPeriodo = ahora;
    }

    Duration duracionPeriodo = Duration.between(inicioPeriodo, finPeriodo);
    LocalDateTime inicioPeriodoAnterior = inicioPeriodo.minus(
            duracionPeriodo.isZero() || duracionPeriodo.isNegative()
                    ? Duration.ofDays(1)
                    : duracionPeriodo);

    LocalDateTime inicio4SemanasAtras = ahora.with(DayOfWeek.MONDAY)
            .toLocalDate().atStartOfDay().minusWeeks(4);
    LocalDateTime fechaMinima = inicioPeriodoAnterior.isBefore(inicio4SemanasAtras)
            ? inicioPeriodoAnterior
            : inicio4SemanasAtras;
    if (inicioDia.isBefore(fechaMinima)) {
      fechaMinima = inicioDia;
    }
    LocalDateTime fechaMaxima = finPeriodo.isAfter(ahora) ? finPeriodo : ahora;

    // Cargar unicamente la ventana temporal acotada
    List<Venta> ventasRango = ventaRepository.findByStatusAndFecha("completed", fechaMinima, fechaMaxima);
    List<Venta> todasEnPeriodo = ventaRepository.findByFecha(inicioPeriodo, finPeriodo);
    List<Producto> productos = productoRepository.findAll();
    Map<UUID, Producto> productosPorId = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(Producto::getId, Function.identity(), (a, b) -> a));

    List<Venta> ventasHoy = filtrarPorRangoInclusivo(ventasRango, inicioDia, ahora);
    List<Venta> ventasPeriodo = filtrarPorRangoInclusivo(ventasRango, inicioPeriodo, finPeriodo);
    List<Venta> ventasPeriodoAnterior = filtrarPorRangoSemiAbierto(
            ventasRango, inicioPeriodoAnterior, inicioPeriodo);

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

    Map<String, BigDecimal> evolucionIngresos = calcularEvolucionIngresos(
            ventasPeriodo, periodoNormalizado, inicioPeriodo, finPeriodo);
    dashboard.setVentasPorDia(evolucionIngresos);
    calcularMejorDia(calcularVentasPorDiaSemana(ventasPeriodo), dashboard);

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

    // Actividad reciente del periodo (incluye completadas y anuladas ordenadas por fecha desc)
    List<Venta> actividadReciente = todasEnPeriodo.stream()
            .sorted(Comparator.comparing(
                    Venta::getCreatedAt,
                    Comparator.nullsLast(Comparator.reverseOrder())))
            .limit(10)
            .toList();

    dashboard.setTopProductos(calcularTopProductos(ventasPeriodo, productosPorId, 5));
    dashboard.setActividadReciente(actividadReciente);
    dashboard.setProductosRentables(obtenerProductosRentables(ventasPeriodo, productosPorId, 5));
    dashboard.setProductosStockBajo(obtenerProductosStockBajo(productos));
    dashboard.setProyeccion(calcularProyeccion(ventasRango));

    // CONVERSION = completadas / total del periodo * 100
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
    return obtenerProductosStockBajo(productoRepository.findAll());
  }

  private List<Producto> obtenerProductosStockBajo(List<Producto> productos) {
    int umbralGlobal = resolverUmbralStockBajo();
    return productos.stream()
            .filter(Producto::estaActivo)
            .filter(p -> {
              int stock = p.getStock() != null ? p.getStock() : 0;
              return stock <= umbralGlobal;
            })
            .sorted(Comparator
                    .comparingInt((Producto p) -> p.getStock() != null ? p.getStock() : 0)
                    .thenComparing(p -> p.getName() != null ? p.getName() : ""))
            .toList();
  }

  private int resolverUmbralStockBajo() {
    if (configuracionRepository == null) {
      return DEFAULT_LOW_STOCK_THRESHOLD;
    }
    return configuracionRepository.obtenerConfiguracionGlobal()
            .map(Configuracion::getLowStockThreshold)
            .filter(threshold -> threshold != null && threshold >= 0)
            .orElse(DEFAULT_LOW_STOCK_THRESHOLD);
  }

  public List<Venta> obtenerActividadReciente(int limite) {
    return ventaRepository.findTopByStatusOrderByCreatedAtDesc("completed", limite);
  }

  public List<Dashboard.ProductoRentable> obtenerProductosRentables(
          List<Venta> ventas, List<Producto> productos, int limite) {
    Map<UUID, Producto> productosPorId = productos.stream()
            .filter(p -> p.getId() != null)
            .collect(Collectors.toMap(Producto::getId, Function.identity(), (a, b) -> a));
    return obtenerProductosRentables(ventas, productosPorId, limite);
  }

  public Dashboard.ProyeccionSemana calcularProyeccion(List<Venta> todasLasVentas) {
    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    LocalDateTime inicioSemanaActual = ahora.with(DayOfWeek.MONDAY).toLocalDate().atStartOfDay();

    BigDecimal totalUltimas4 = BigDecimal.ZERO;
    long totalVentasUltimas4 = 0;
    List<BigDecimal> semanasConIngresos = new ArrayList<>();

    for (int i = 1; i <= 4; i++) {
      LocalDateTime inicio = inicioSemanaActual.minusWeeks(i);
      LocalDateTime fin = inicio.plusWeeks(1);

      List<Venta> ventasDeEsaSemana = filtrarPorRangoSemiAbierto(todasLasVentas, inicio, fin);
      BigDecimal ingresosSemana = calcularIngresos(ventasDeEsaSemana);

      if (ingresosSemana.compareTo(BigDecimal.ZERO) > 0) {
        totalUltimas4 = totalUltimas4.add(ingresosSemana);
        totalVentasUltimas4 += ventasDeEsaSemana.size();
        semanasConIngresos.add(ingresosSemana); // indice 0 = semana mas reciente
      }
    }

    int semanasConVentas = semanasConIngresos.size();
    BigDecimal proyeccion = semanasConVentas > 0
            ? totalUltimas4.divide(BigDecimal.valueOf(semanasConVentas), 2, RoundingMode.HALF_UP)
            : BigDecimal.ZERO;

    String confianza = semanasConVentas >= 3 ? "Alta"
            : semanasConVentas == 2 ? "Media" : "Baja";

    long ventasEstimadas = semanasConVentas > 0
            ? Math.round((double) totalVentasUltimas4 / semanasConVentas)
            : 0L;

    String tendencia = calcularTendenciaProyeccion(semanasConIngresos);

    return new Dashboard.ProyeccionSemana(proyeccion, ventasEstimadas, confianza, tendencia);
  }

  private String calcularTendenciaProyeccion(List<BigDecimal> semanasRecientesDesc) {
    if (semanasRecientesDesc.size() < 2) {
      return "Estable";
    }
    BigDecimal masReciente = semanasRecientesDesc.get(0);
    BigDecimal promedioPrevias = semanasRecientesDesc.subList(1, semanasRecientesDesc.size())
            .stream()
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .divide(BigDecimal.valueOf(semanasRecientesDesc.size() - 1), 4, RoundingMode.HALF_UP);

    if (promedioPrevias.compareTo(BigDecimal.ZERO) <= 0) {
      return "Estable";
    }

    BigDecimal deltaPct = masReciente.subtract(promedioPrevias)
            .divide(promedioPrevias, 4, RoundingMode.HALF_UP)
            .multiply(BigDecimal.valueOf(100))
            .setScale(0, RoundingMode.HALF_UP);

    int pct = deltaPct.intValue();
    if (Math.abs(pct) < 3) {
      return "Estable";
    }
    return (pct > 0 ? "+" : "") + pct + "%";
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

  private Map<String, BigDecimal> calcularEvolucionIngresos(
          List<Venta> ventas,
          String periodo,
          LocalDateTime inicio,
          LocalDateTime fin) {

    if ("hoy".equals(periodo) || inicio.toLocalDate().equals(fin.toLocalDate())) {
      return calcularVentasPorBloquesHorarios(ventas);
    }

    if ("semana".equals(periodo)) {
      return calcularVentasPorDiaSemana(ventas);
    }

    long dias = ChronoUnit.DAYS.between(inicio.toLocalDate(), fin.toLocalDate()) + 1;
    if (dias <= 31) {
      return calcularVentasPorFechaDiaria(ventas, inicio.toLocalDate(), fin.toLocalDate());
    }

    return calcularVentasPorMes(ventas, inicio.toLocalDate(), fin.toLocalDate());
  }

  private Map<String, BigDecimal> calcularVentasPorBloquesHorarios(List<Venta> ventas) {
    Map<Integer, BigDecimal> porBloque = new LinkedHashMap<>();
    for (int h = 0; h < 24; h += 3) {
      porBloque.put(h, BigDecimal.ZERO);
    }
    for (Venta venta : ventas) {
      if (venta.getCreatedAt() != null) {
        int bloque = (venta.getCreatedAt().getHour() / 3) * 3;
        porBloque.merge(
                bloque,
                venta.getTotal() != null ? venta.getTotal() : BigDecimal.ZERO,
                BigDecimal::add);
      }
    }

    // Mostrar franja comercial 09h-21h por defecto y expandir si hubo ventas fuera de horario
    int primerBloque = 9;
    int ultimoBloque = 21;
    for (Map.Entry<Integer, BigDecimal> entry : porBloque.entrySet()) {
      if (entry.getValue().compareTo(BigDecimal.ZERO) > 0) {
        primerBloque = Math.min(primerBloque, entry.getKey());
        ultimoBloque = Math.max(ultimoBloque, entry.getKey());
      }
    }

    Map<String, BigDecimal> resultado = new LinkedHashMap<>();
    for (int h = primerBloque; h <= ultimoBloque; h += 3) {
      resultado.put(String.format("%02dh", h), porBloque.getOrDefault(h, BigDecimal.ZERO));
    }
    return resultado;
  }

  private Map<String, BigDecimal> calcularVentasPorFechaDiaria(
          List<Venta> ventas, LocalDate desde, LocalDate hasta) {
    Map<LocalDate, BigDecimal> porFecha = new LinkedHashMap<>();
    for (LocalDate d = desde; !d.isAfter(hasta); d = d.plusDays(1)) {
      porFecha.put(d, BigDecimal.ZERO);
    }
    for (Venta venta : ventas) {
      if (venta.getCreatedAt() != null) {
        LocalDate fecha = venta.getCreatedAt().toLocalDate();
        if (porFecha.containsKey(fecha)) {
          porFecha.merge(
                  fecha,
                  venta.getTotal() != null ? venta.getTotal() : BigDecimal.ZERO,
                  BigDecimal::add);
        }
      }
    }

    Map<String, BigDecimal> resultado = new LinkedHashMap<>();
    for (Map.Entry<LocalDate, BigDecimal> entry : porFecha.entrySet()) {
      resultado.put(entry.getKey().format(DIA_MES_FMT), entry.getValue());
    }
    return resultado;
  }

  private Map<String, BigDecimal> calcularVentasPorMes(
          List<Venta> ventas, LocalDate desde, LocalDate hasta) {
    Map<YearMonth, BigDecimal> porMes = new LinkedHashMap<>();
    YearMonth startYm = YearMonth.from(desde);
    YearMonth endYm = YearMonth.from(hasta);
    for (YearMonth ym = startYm; !ym.isAfter(endYm); ym = ym.plusMonths(1)) {
      porMes.put(ym, BigDecimal.ZERO);
    }
    for (Venta venta : ventas) {
      if (venta.getCreatedAt() != null) {
        YearMonth ym = YearMonth.from(venta.getCreatedAt());
        if (porMes.containsKey(ym)) {
          porMes.merge(
                  ym,
                  venta.getTotal() != null ? venta.getTotal() : BigDecimal.ZERO,
                  BigDecimal::add);
        }
      }
    }

    Map<String, BigDecimal> resultado = new LinkedHashMap<>();
    for (Map.Entry<YearMonth, BigDecimal> entry : porMes.entrySet()) {
      String label = entry.getKey().atDay(1).format(MES_ANIO_FMT);
      resultado.put(Character.toUpperCase(label.charAt(0)) + label.substring(1), entry.getValue());
    }
    return resultado;
  }

  private Map<String, BigDecimal> calcularVentasPorDiaSemana(List<Venta> ventas) {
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

  private List<Dashboard.ProductoRentable> obtenerProductosRentables(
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

              return new Dashboard.ProductoRentable(
                      nombre,
                      categoria,
                      acc.unidades,
                      ingresos,
                      margen,
                      gananciaGenerada);
            })
            .sorted(Comparator
                    .comparing(Dashboard.ProductoRentable::ingresos)
                    .thenComparing(Dashboard.ProductoRentable::gananciaGenerada)
                    .reversed())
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

  private static final class ProductoAcumulado {
    final String nombreFallback;
    int unidades = 0;
    BigDecimal ingresos = BigDecimal.ZERO;
    BigDecimal costoTotal = BigDecimal.ZERO;

    ProductoAcumulado(String nombreFallback) {
      this.nombreFallback = nombreFallback;
    }
  }
}
