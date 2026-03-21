package com.emersondev.infrastructure.web.controller;

import com.emersondev.domain.model.*;
import com.emersondev.domain.repository.*;
import com.emersondev.domain.service.GamificationDomainService;
import com.emersondev.infrastructure.persistence.repository.UsuarioRepositoryAdapter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@RestController
@RequestMapping("/api/gamification")
@RequiredArgsConstructor
public class GamificationController {

  private final GamificationDomainService gamificationService;
  private final AchievementRepository achievementRepository;
  private final UserStatsRepository userStatsRepository;
  private final GoalRepository goalRepository;
  private final UsuarioRepositoryAdapter usuarioRepository;

  // GET /api/gamification/achievements
  // Logros globales (los 13 predefinidos)
  @GetMapping("/achievements")
  public ResponseEntity<List<Achievement>> obtenerLogros() {
    return ResponseEntity.ok(
            achievementRepository.findAll());
  }

  // GET /api/gamification/me/achievements
  // Logros del usuario autenticado con su progreso
  @GetMapping("/me/achievements")
  public ResponseEntity<List<UserAchievement>> misLogros(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    List<UserAchievement> logros =
            achievementRepository.findByUserId(userId);

    // Si no tiene logros inicializados, inicializarlos
    if (logros.isEmpty()) {
      gamificationService.inicializarLogrosUsuario(userId);
      logros = achievementRepository.findByUserId(userId);
    }

    return ResponseEntity.ok(logros);
  }

  // GET /api/gamification/me/stats
  // Estadísticas del usuario autenticado
  @GetMapping("/me/stats")
  public ResponseEntity<UserStats> misStats(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());

    UserStats stats = userStatsRepository
            .findByUserId(userId)
            .orElseGet(() -> {
              gamificationService
                      .inicializarLogrosUsuario(userId);
              return userStatsRepository
                      .findByUserId(userId).orElseThrow();
            });

    return ResponseEntity.ok(stats);
  }

  // GET /api/gamification/me/goals
  // Metas activas del usuario autenticado
  @GetMapping("/me/goals")
  public ResponseEntity<List<Goal>> misMetas(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    List<Goal> metas = goalRepository
            .findByUserIdAndStatus(userId, "active");

    return ResponseEntity.ok(metas);
  }

  // GET /api/gamification/leaderboard
  // Ranking de todos los usuarios
  // GET /api/gamification/leaderboard
  @GetMapping("/leaderboard")
  public ResponseEntity<List<Map<String, Object>>> leaderboard() {

    List<UserStats> allStats = userStatsRepository.findAll();

    List<Map<String, Object>> ranking = allStats.stream()
            .sorted((a, b) -> Integer.compare(
                    b.getTotalPoints() != null
                            ? b.getTotalPoints() : 0,
                    a.getTotalPoints() != null
                            ? a.getTotalPoints() : 0))
            .map(stats -> {
              int logrosDesbloqueados =
                      achievementRepository
                              .findByUserId(stats.getUserId())
                              .stream()
                              .filter(UserAchievement::isUnlocked)
                              .mapToInt(ua -> 1)
                              .sum();

              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("userId", stats.getUserId());
              entry.put("totalPoints", stats.getTotalPoints() != null
                      ? stats.getTotalPoints() : 0);
              entry.put("level", stats.getLevel() != null
                      ? stats.getLevel() : 1);
              entry.put("totalSales",
                      stats.getTotalSalesCompleted() != null
                              ? stats.getTotalSalesCompleted() : 0);
              entry.put("currentStreak",
                      stats.getCurrentStreak() != null
                              ? stats.getCurrentStreak() : 0);
              entry.put("achievementsCount", logrosDesbloqueados);
              return entry;
            })
            .toList();

    return ResponseEntity.ok(ranking);
  }

  // POST /api/gamification/me/initialize
  // Inicializar logros para el usuario actual
  @PostMapping("/me/initialize")
  public ResponseEntity<Void> inicializar(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    gamificationService.inicializarLogrosUsuario(userId);
    return ResponseEntity.ok().build();
  }

  // Helper — obtener UUID del usuario por email
  private UUID obtenerUserId(String email) {
    return usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new RuntimeException(
                    "Usuario no encontrado: " + email))
            .getId();
  }
}