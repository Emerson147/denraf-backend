package com.emersondev.infrastructure.web.controller;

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
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/gamification")
@RequiredArgsConstructor
public class GamificationController {

  public static class GoalRequestDTO {
    @NotNull(message = "El userId es obligatorio")
    public UUID userId;

    @Size(max = 120, message = "El titulo no puede exceder 120 caracteres")
    public String title;

    @Size(max = 255, message = "La descripcion no puede exceder 255 caracteres")
    public String description;

    @Pattern(regexp = "sales_count|revenue", message = "La metrica debe ser sales_count o revenue")
    public String metric;

    @Positive(message = "El objetivo debe ser mayor a 0")
    public Integer target;
  }

  private final GamificationDomainService gamificationService;
  private final AchievementRepository achievementRepository;
  private final UserStatsRepository userStatsRepository;
  private final GoalRepository goalRepository;
  private final UsuarioRepository usuarioRepository;

  // GET /api/gamification/achievements
  @GetMapping("/achievements")
  public ResponseEntity<List<Achievement>> obtenerLogros() {
    return ResponseEntity.ok(achievementRepository.findAll());
  }

  // GET /api/gamification/me/achievements
  @GetMapping("/me/achievements")
  public ResponseEntity<List<UserAchievement>> misLogros(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    List<UserAchievement> logros = achievementRepository.findByUserId(userId);

    if (logros.isEmpty()) {
      gamificationService.inicializarLogrosUsuario(userId);
      logros = achievementRepository.findByUserId(userId);
    }

    return ResponseEntity.ok(logros);
  }

  // GET /api/gamification/me/stats
  @GetMapping("/me/stats")
  public ResponseEntity<UserStats> misStats(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());

    UserStats stats = userStatsRepository
            .findByUserId(userId)
            .orElseGet(() -> {
              gamificationService.inicializarLogrosUsuario(userId);
              return userStatsRepository.findByUserId(userId).orElseThrow();
            });

    return ResponseEntity.ok(stats);
  }

  // GET /api/gamification/me/goals
  @GetMapping("/me/goals")
  public ResponseEntity<List<Goal>> misMetas(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    List<Goal> metas = goalRepository.findByUserIdAndStatus(userId, "active");

    if (metas.isEmpty()) {
      gamificationService.inicializarMetasDefecto(userId);
      metas = goalRepository.findByUserIdAndStatus(userId, "active");
    }

    return ResponseEntity.ok(metas);
  }

  // GET /api/gamification/leaderboard
  @GetMapping("/leaderboard")
  public ResponseEntity<List<Map<String, Object>>> leaderboard() {

    List<Usuario> allUsers = usuarioRepository.findAllActivos();

    List<Map<String, Object>> ranking = allUsers.stream()
            .map(user -> {
              UserStats stats = userStatsRepository.findByUserId(user.getId()).orElse(null);

              int totalPoints = stats != null && stats.getTotalPoints() != null
                      ? stats.getTotalPoints() : 0;
              int level = stats != null && stats.getLevel() != null
                      ? stats.getLevel() : 1;
              int totalSales = stats != null && stats.getTotalSalesCompleted() != null
                      ? stats.getTotalSalesCompleted() : 0;
              BigDecimal totalRevenue = stats != null && stats.getTotalRevenueGenerated() != null
                      ? stats.getTotalRevenueGenerated() : BigDecimal.ZERO;
              int currentStreak = stats != null && stats.getCurrentStreak() != null
                      ? stats.getCurrentStreak() : 0;

              int logrosDesbloqueados = achievementRepository
                      .findByUserId(user.getId())
                      .stream()
                      .filter(UserAchievement::isUnlocked)
                      .mapToInt(ua -> 1)
                      .sum();

              Map<String, Object> entry = new LinkedHashMap<>();
              entry.put("userId", user.getId());
              entry.put("userName", user.getNombre() != null ? user.getNombre() : "Usuario");
              entry.put("totalPoints", totalPoints);
              entry.put("level", level);
              entry.put("totalSales", totalSales);
              entry.put("totalRevenue", totalRevenue);
              entry.put("currentStreak", currentStreak);
              entry.put("achievementsCount", logrosDesbloqueados);

              return entry;
            })
            .sorted((a, b) -> Integer.compare(
                    (Integer) b.get("totalPoints"),
                    (Integer) a.get("totalPoints")))
            .toList();

    return ResponseEntity.ok(ranking);
  }

  // POST /api/gamification/me/initialize
  @PostMapping("/me/initialize")
  public ResponseEntity<Void> inicializar(
          @AuthenticationPrincipal UserDetails userDetails) {

    UUID userId = obtenerUserId(userDetails.getUsername());
    gamificationService.inicializarLogrosUsuario(userId);
    return ResponseEntity.ok().build();
  }

  private UUID obtenerUserId(String email) {
    return usuarioRepository.findByEmail(email)
            .orElseThrow(() -> new UsuarioNotFoundException(email))
            .getId();
  }

  // POST /api/gamification/admin/goals (solo ADMIN)
  @PostMapping("/admin/goals")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Goal> asignarMetaComoAdmin(
          @Valid @RequestBody GoalRequestDTO request) {

    if (!usuarioRepository.existsById(request.userId)) {
      throw new UsuarioNotFoundException(request.userId.toString());
    }

    Goal nMeta = new Goal();
    nMeta.setUserId(request.userId);
    nMeta.setTitle(request.title != null && !request.title.isBlank()
            ? request.title : "Meta Asignada");
    nMeta.setDescription(request.description != null && !request.description.isBlank()
            ? request.description : "Meta propuesta por administrador");
    nMeta.setType("monthly");
    nMeta.setMetric(request.metric != null ? request.metric : "sales_count");
    nMeta.setTarget(request.target != null ? request.target : 1);
    nMeta.setCurrent(0);
    nMeta.setStartDate(LocalDateTime.now());
    nMeta.setEndDate(LocalDateTime.now().plusMonths(1));
    nMeta.setStatus("active");

    Goal saved = goalRepository.save(nMeta);
    return ResponseEntity.status(HttpStatus.CREATED).body(saved);
  }
}
