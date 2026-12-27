package com.emersondev.application.usecase.gamification;

import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.Achievement;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.UserAchievement;
import com.emersondev.domain.model.UserStats;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.AchievementRepository;
import com.emersondev.domain.repository.GoalRepository;
import com.emersondev.domain.repository.UserStatsRepository;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.domain.service.GamificationDomainService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class GestionarGamificacionUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final GamificationDomainService gamificationDomainService;
  private final AchievementRepository achievementRepository;
  private final UserStatsRepository userStatsRepository;
  private final GoalRepository goalRepository;
  private final UsuarioRepository usuarioRepository;

  @Transactional(readOnly = true)
  public List<Achievement> obtenerLogrosGlobales() {
    return achievementRepository.findAll();
  }

  @Transactional
  public List<UserAchievement> obtenerLogrosUsuario(String email) {
    UUID userId = obtenerUserIdPorEmail(email);
    List<UserAchievement> logros = achievementRepository.findByUserId(userId);
    if (logros.isEmpty()) {
      gamificationDomainService.inicializarLogrosUsuario(userId);
      logros = achievementRepository.findByUserId(userId);
    }
    return logros;
  }

  @Transactional
  public UserStats obtenerStatsUsuario(String email) {
    UUID userId = obtenerUserIdPorEmail(email);
    return userStatsRepository.findByUserId(userId)
            .orElseGet(() -> {
              gamificationDomainService.inicializarLogrosUsuario(userId);
              return userStatsRepository.findByUserId(userId).orElseThrow();
            });
  }

  @Transactional
  public List<Goal> obtenerMetasUsuario(String email) {
    UUID userId = obtenerUserIdPorEmail(email);
    List<Goal> activas = goalRepository.findByUserIdAndStatus(userId, "active");
    if (activas.isEmpty()) {
      gamificationDomainService.inicializarMetasDefecto(userId);
    }
    return goalRepository.findByUserId(userId);
  }

  @Transactional
  public void inicializarUsuario(String email) {
    UUID userId = obtenerUserIdPorEmail(email);
    gamificationDomainService.inicializarLogrosUsuario(userId);
  }

  @Transactional
  public Goal asignarMetaComoAdmin(
          UUID userId,
          String title,
          String description,
          String metric,
          Integer target) {
    return asignarMetaComoAdmin(userId, title, description, metric, target, "monthly", null);
  }

  @Transactional
  public Goal asignarMetaComoAdmin(
          UUID userId,
          String title,
          String description,
          String metric,
          Integer target,
          String type,
          String reward) {

    if (!usuarioRepository.existsById(userId)) {
      throw new UsuarioNotFoundException(userId.toString());
    }

    String tipoNormalizado = (type != null && !type.isBlank()) ? type.trim().toLowerCase() : "monthly";
    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    LocalDateTime fechaFin = switch (tipoNormalizado) {
      case "daily" -> ahora.toLocalDate().atTime(23, 59, 59);
      case "weekly" -> ahora.plusDays(7).toLocalDate().atTime(23, 59, 59);
      case "custom" -> ahora.plusDays(14).toLocalDate().atTime(23, 59, 59);
      default -> ahora.plusMonths(1).toLocalDate().atTime(23, 59, 59);
    };

    Goal meta = new Goal();
    meta.setUserId(userId);
    meta.setTitle(title != null && !title.isBlank() ? title.trim() : "Meta Asignada");
    meta.setDescription(description != null && !description.isBlank()
            ? description.trim()
            : "Meta propuesta por administrador");
    meta.setType(tipoNormalizado);
    meta.setMetric(metric != null ? metric : "sales_count");
    meta.setTarget(target != null ? target : 1);
    meta.setCurrent(0);
    meta.setStartDate(ahora);
    meta.setEndDate(fechaFin);
    meta.setStatus("active");
    meta.setReward(reward != null && !reward.isBlank() ? reward.trim() : null);

    return goalRepository.save(meta);
  }

  @Transactional
  public void eliminarMetaComoAdmin(UUID goalId) {
    Goal existente = goalRepository.findById(goalId)
            .orElseThrow(() -> new IllegalArgumentException("Meta no encontrada: " + goalId));
    goalRepository.deleteById(existente.getId());
  }

  @Transactional(readOnly = true)
  public List<LeaderboardEntry> obtenerLeaderboard() {
    // 3 consultas fijas (O(1) en queries) en lugar de 1 + U * (2 + A)
    List<Usuario> usuariosActivos = usuarioRepository.findAllActivos();
    Map<UUID, UserStats> statsPorUsuario = userStatsRepository.findAll().stream()
            .filter(s -> s.getUserId() != null)
            .collect(Collectors.toMap(UserStats::getUserId, Function.identity(), (a, b) -> a));
    Map<UUID, Long> logrosPorUsuario = achievementRepository.countUnlockedByUser();

    return usuariosActivos.stream()
            .map(user -> construirEntradaLeaderboard(
                    user,
                    statsPorUsuario.get(user.getId()),
                    logrosPorUsuario.getOrDefault(user.getId(), 0L)))
            .sorted(Comparator.comparingInt(LeaderboardEntry::totalPoints).reversed()
                    .thenComparing(LeaderboardEntry::userName))
            .toList();
  }

  private LeaderboardEntry construirEntradaLeaderboard(
          Usuario user,
          UserStats stats,
          long logrosDesbloqueados) {

    int totalPoints = stats != null && stats.getTotalPoints() != null ? stats.getTotalPoints() : 0;
    int level = stats != null && stats.getLevel() != null ? stats.getLevel() : 1;
    int totalSales = stats != null && stats.getTotalSalesCompleted() != null
            ? stats.getTotalSalesCompleted() : 0;
    BigDecimal totalRevenue = stats != null && stats.getTotalRevenueGenerated() != null
            ? stats.getTotalRevenueGenerated() : BigDecimal.ZERO;
    int currentStreak = stats != null && stats.getCurrentStreak() != null
            ? stats.getCurrentStreak() : 0;

    return new LeaderboardEntry(
            user.getId(),
            user.getNombre() != null ? user.getNombre() : "Usuario",
            totalPoints,
            level,
            totalSales,
            totalRevenue,
            currentStreak,
            logrosDesbloqueados
    );
  }

  private UUID obtenerUserIdPorEmail(String email) {
    return usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UsuarioNotFoundException(email))
            .getId();
  }

  public record LeaderboardEntry(
          UUID userId,
          String userName,
          int totalPoints,
          int level,
          int totalSales,
          BigDecimal totalRevenue,
          int currentStreak,
          long achievementsCount
  ) {
  }
}
