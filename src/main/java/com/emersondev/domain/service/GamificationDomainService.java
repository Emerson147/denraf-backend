package com.emersondev.domain.service;

import com.emersondev.domain.model.Achievement;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.UserAchievement;
import com.emersondev.domain.model.UserStats;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.AchievementRepository;
import com.emersondev.domain.repository.GoalRepository;
import com.emersondev.domain.repository.UserStatsRepository;
import com.emersondev.domain.repository.VentaRepository;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

public class GamificationDomainService {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final BigDecimal UMBRAL_VENTA_GRANDE = new BigDecimal("200");

  private final AchievementRepository achievementRepository;
  private final UserStatsRepository userStatsRepository;
  private final GoalRepository goalRepository;
  private final VentaRepository ventaRepository;
  private final Clock clock;

  public GamificationDomainService(
          AchievementRepository achievementRepository,
          UserStatsRepository userStatsRepository,
          GoalRepository goalRepository,
          VentaRepository ventaRepository) {
    this(achievementRepository, userStatsRepository, goalRepository, ventaRepository,
            Clock.system(ZONA_PERU));
  }

  public GamificationDomainService(
          AchievementRepository achievementRepository,
          UserStatsRepository userStatsRepository,
          GoalRepository goalRepository,
          VentaRepository ventaRepository,
          Clock clock) {
    this.achievementRepository = achievementRepository;
    this.userStatsRepository = userStatsRepository;
    this.goalRepository = goalRepository;
    this.ventaRepository = ventaRepository;
    this.clock = clock;
  }

  public void verificarLogros(UUID userId, Venta ventaRegistrada) {
    if (userId == null) {
      return;
    }

    // Consulta filtrada exclusivamente al vendedor/usuario (sin escanear todas las ventas)
    List<Venta> ventasUsuario = new ArrayList<>(
            ventaRepository.findCompletedByVendedorOrUserId(userId));

    if (ventaRegistrada != null && "completed".equals(ventaRegistrada.getStatus())) {
      boolean contieneVentaActual = ventasUsuario.stream()
              .anyMatch(v -> v.getId() != null && v.getId().equals(ventaRegistrada.getId()));
      if (!contieneVentaActual) {
        ventasUsuario.add(ventaRegistrada);
      }
    }

    int totalVentas = ventasUsuario.size();
    BigDecimal totalIngresos = ventasUsuario.stream()
            .map(Venta::getTotal)
            .filter(Objects::nonNull)
            .reduce(BigDecimal.ZERO, BigDecimal::add);

    int rachaActual = calcularRacha(ventasUsuario);
    LocalDateTime ahora = LocalDateTime.now(clock);

    List<UserAchievement> logros = achievementRepository.findByUserId(userId);
    int puntosGanados = 0;

    for (UserAchievement logro : logros) {
      if (logro.isUnlocked()) {
        continue;
      }

      int progresoAnterior = logro.getProgress() != null ? logro.getProgress() : 0;
      int nuevoProgreso = calcularProgreso(
              logro.getAchievementKey(),
              totalVentas,
              totalIngresos,
              rachaActual,
              ventaRegistrada);

      boolean cambioProgreso = nuevoProgreso != progresoAnterior;
      logro.setProgress(nuevoProgreso);

      boolean desbloqueadoAhora = false;
      if (logro.puedeDesbloquear()) {
        logro.desbloquear(ahora);
        desbloqueadoAhora = true;
        if (logro.getPoints() != null) {
          puntosGanados += logro.getPoints();
        }
      }

      // Solo persistir logros cuyo progreso o estado realmente cambio
      if (cambioProgreso || desbloqueadoAhora) {
        achievementRepository.saveUserAchievement(logro);
      }
    }

    actualizarStats(userId, totalVentas, totalIngresos, rachaActual, puntosGanados, ahora);
    actualizarMetas(userId, ventasUsuario, ahora);
  }

  private int calcularProgreso(
          String key,
          int totalVentas,
          BigDecimal totalIngresos,
          int racha,
          Venta ventaActual) {

    if (key == null) {
      return 0;
    }

    return switch (key) {
      case "ach-first-sale",
           "ach-10-sales",
           "ach-50-sales",
           "ach-100-sales",
           "ach-500-sales" -> totalVentas;

      case "ach-500-revenue",
           "ach-2k-revenue",
           "ach-4k-revenue",
           "ach-5k-revenue" -> totalIngresos.intValue();

      case "ach-streak-7",
           "ach-streak-30" -> racha;

      case "ach-big-sale" -> ventaActual != null
              && ventaActual.getTotal() != null
              && ventaActual.getTotal().compareTo(UMBRAL_VENTA_GRANDE) >= 0 ? 1 : 0;

      case "ach-early-bird" -> ventaActual != null
              && ventaActual.getCreatedAt() != null
              && ventaActual.getCreatedAt().getHour() < 10 ? 1 : 0;

      default -> 0;
    };
  }

  private int calcularRacha(List<Venta> ventas) {
    if (ventas.isEmpty()) {
      return 0;
    }

    LocalDate hoy = LocalDate.now(clock);
    Set<LocalDate> diasConVentas = new HashSet<>();
    for (Venta venta : ventas) {
      if (venta.getCreatedAt() != null) {
        diasConVentas.add(venta.getCreatedAt().toLocalDate());
      }
    }

    int racha = 0;
    LocalDate diaActual = hoy;
    while (diasConVentas.contains(diaActual)) {
      racha++;
      diaActual = diaActual.minusDays(1);
    }

    return racha;
  }

  private void actualizarStats(
          UUID userId,
          int totalVentas,
          BigDecimal totalIngresos,
          int rachaActual,
          int puntosGanados,
          LocalDateTime ahora) {

    UserStats stats = userStatsRepository
            .findByUserId(userId)
            .orElseGet(() -> crearStatsInicial(userId, ahora));

    if (puntosGanados > 0) {
      stats.agregarPuntos(puntosGanados);
    }

    stats.setTotalSalesCompleted(totalVentas);
    stats.setTotalRevenueGenerated(totalIngresos);
    stats.setCurrentStreak(rachaActual);

    int rachaMaxima = stats.getLongestStreak() != null ? stats.getLongestStreak() : 0;
    if (rachaActual > rachaMaxima) {
      stats.setLongestStreak(rachaActual);
    }

    userStatsRepository.save(stats);
  }

  private void actualizarMetas(
          UUID userId,
          List<Venta> ventasUsuario,
          LocalDateTime ahora) {

    List<Goal> metas = goalRepository.findByUserIdAndStatus(userId, "active");

    for (Goal meta : metas) {
      if (meta.getEndDate() != null && ahora.isAfter(meta.getEndDate())) {
        meta.setStatus("failed");
        goalRepository.save(meta);
        continue;
      }

      List<Venta> ventasEnPeriodo = ventasUsuario.stream()
              .filter(v -> v.getCreatedAt() != null
                      && (meta.getStartDate() == null || !v.getCreatedAt().isBefore(meta.getStartDate()))
                      && (meta.getEndDate() == null || !v.getCreatedAt().isAfter(meta.getEndDate())))
              .toList();

      int totalVentasPeriodo = ventasEnPeriodo.size();
      BigDecimal totalIngresosPeriodo = ventasEnPeriodo.stream()
              .map(Venta::getTotal)
              .filter(Objects::nonNull)
              .reduce(BigDecimal.ZERO, BigDecimal::add);

      String metric = meta.getMetric() != null ? meta.getMetric() : "";
      int nuevoProgreso = switch (metric) {
        case "sales_count" -> totalVentasPeriodo;
        case "revenue" -> totalIngresosPeriodo.intValue();
        default -> 0;
      };

      int progresoAnterior = meta.getCurrent() != null ? meta.getCurrent() : 0;
      String estadoAnterior = meta.getStatus();

      meta.setCurrent(nuevoProgreso);
      if (meta.estaCompleta()) {
        meta.setStatus("completed");
      }

      if (nuevoProgreso != progresoAnterior || !Objects.equals(estadoAnterior, meta.getStatus())) {
        goalRepository.save(meta);
      }
    }
  }

  public void inicializarLogrosUsuario(UUID userId) {
    List<Achievement> todosLosLogros = achievementRepository.findAll();
    Set<String> clavesExistentes = achievementRepository.findByUserId(userId).stream()
            .map(UserAchievement::getAchievementKey)
            .filter(Objects::nonNull)
            .collect(Collectors.toSet());

    for (Achievement logro : todosLosLogros) {
      if (!clavesExistentes.contains(logro.getAchievementKey())) {
        UserAchievement ua = new UserAchievement();
        ua.setUserId(userId);
        ua.setAchievementId(logro.getId());
        ua.setAchievementKey(logro.getAchievementKey());
        ua.setTitle(logro.getTitle());
        ua.setDescription(logro.getDescription());
        ua.setIcon(logro.getIcon());
        ua.setCategory(logro.getCategory());
        ua.setTier(logro.getTier());
        ua.setRequirement(logro.getRequirement());
        ua.setPoints(logro.getPoints());
        ua.setProgress(0);
        ua.setUnlocked(false);

        achievementRepository.saveUserAchievement(ua);
      }
    }

    LocalDateTime ahora = LocalDateTime.now(clock);
    userStatsRepository.findByUserId(userId)
            .orElseGet(() -> userStatsRepository.save(crearStatsInicial(userId, ahora)));

    inicializarMetasDefecto(userId);
  }

  public void inicializarMetasDefecto(UUID userId) {
    List<Goal> metasExistentes = goalRepository.findByUserIdAndStatus(userId, "active");
    if (!metasExistentes.isEmpty()) {
      return;
    }

    LocalDateTime ahora = LocalDateTime.now(clock);

    Goal metaSemanal = new Goal();
    metaSemanal.setUserId(userId);
    metaSemanal.setTitle("Meta Semanal");
    metaSemanal.setDescription("10 ventas esta semana");
    metaSemanal.setType("weekly");
    metaSemanal.setMetric("sales_count");
    metaSemanal.setTarget(10);
    metaSemanal.setCurrent(0);
    metaSemanal.setStartDate(ahora);
    metaSemanal.setEndDate(ahora.plusDays(7));
    metaSemanal.setStatus("active");
    goalRepository.save(metaSemanal);

    LocalDate inicioMes = ahora.toLocalDate().withDayOfMonth(1);
    LocalDate finMes = inicioMes.plusMonths(1).minusDays(1);

    Goal metaMensual = new Goal();
    metaMensual.setUserId(userId);
    metaMensual.setTitle("Meta Mensual");
    metaMensual.setDescription("S/ 4,000 en ventas este mes");
    metaMensual.setType("monthly");
    metaMensual.setMetric("revenue");
    metaMensual.setTarget(4000);
    metaMensual.setCurrent(0);
    metaMensual.setStartDate(inicioMes.atStartOfDay());
    metaMensual.setEndDate(LocalDateTime.of(finMes, LocalTime.of(23, 59, 59)));
    metaMensual.setStatus("active");
    goalRepository.save(metaMensual);
  }

  private UserStats crearStatsInicial(UUID userId, LocalDateTime ahora) {
    UserStats stats = new UserStats();
    stats.setUserId(userId);
    stats.setTotalPoints(0);
    stats.setLevel(1);
    stats.setCurrentStreak(0);
    stats.setLongestStreak(0);
    stats.setTotalSalesCompleted(0);
    stats.setTotalRevenueGenerated(BigDecimal.ZERO);
    stats.setJoinedAt(ahora);
    return stats;
  }
}
