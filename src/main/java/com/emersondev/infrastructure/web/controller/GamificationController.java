package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.gamification.GestionarGamificacionUseCase;
import com.emersondev.application.usecase.gamification.GestionarGamificacionUseCase.LeaderboardEntry;
import com.emersondev.domain.model.Achievement;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.UserAchievement;
import com.emersondev.domain.model.UserStats;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/gamification")
@RequiredArgsConstructor
public class GamificationController {

  public record GoalRequest(
          @NotNull(message = "El userId es obligatorio")
          UUID userId,

          @Size(max = 120, message = "El titulo no puede exceder 120 caracteres")
          String title,

          @Size(max = 255, message = "La descripcion no puede exceder 255 caracteres")
          String description,

          @Pattern(regexp = "sales_count|revenue", message = "La metrica debe ser sales_count o revenue")
          String metric,

          @Positive(message = "El objetivo debe ser mayor a 0")
          Integer target,

          @Pattern(regexp = "daily|weekly|monthly|custom", message = "El periodo debe ser daily, weekly, monthly o custom")
          String type,

          @Size(max = 120, message = "La recompensa no puede exceder 120 caracteres")
          String reward
  ) {
  }

  private final GestionarGamificacionUseCase gamificacionUseCase;

  // GET /api/gamification/achievements
  @GetMapping("/achievements")
  public ResponseEntity<List<Achievement>> obtenerLogros() {
    return ResponseEntity.ok(gamificacionUseCase.obtenerLogrosGlobales());
  }

  // GET /api/gamification/me/achievements
  @GetMapping("/me/achievements")
  public ResponseEntity<List<UserAchievement>> misLogros(
          @AuthenticationPrincipal UserDetails userDetails) {
    return ResponseEntity.ok(
            gamificacionUseCase.obtenerLogrosUsuario(userDetails.getUsername()));
  }

  // GET /api/gamification/me/stats
  @GetMapping("/me/stats")
  public ResponseEntity<UserStats> misStats(
          @AuthenticationPrincipal UserDetails userDetails) {
    return ResponseEntity.ok(
            gamificacionUseCase.obtenerStatsUsuario(userDetails.getUsername()));
  }

  // GET /api/gamification/me/goals
  @GetMapping("/me/goals")
  public ResponseEntity<List<Goal>> misMetas(
          @AuthenticationPrincipal UserDetails userDetails) {
    return ResponseEntity.ok(
            gamificacionUseCase.obtenerMetasUsuario(userDetails.getUsername()));
  }

  // GET /api/gamification/leaderboard
  @GetMapping("/leaderboard")
  public ResponseEntity<List<LeaderboardEntry>> leaderboard() {
    return ResponseEntity.ok(gamificacionUseCase.obtenerLeaderboard());
  }

  // POST /api/gamification/me/initialize
  @PostMapping("/me/initialize")
  public ResponseEntity<Void> inicializar(
          @AuthenticationPrincipal UserDetails userDetails) {
    gamificacionUseCase.inicializarUsuario(userDetails.getUsername());
    return ResponseEntity.ok().build();
  }

  // POST /api/gamification/admin/goals (solo ADMIN)
  @PostMapping("/admin/goals")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Goal> asignarMetaComoAdmin(
          @Valid @RequestBody GoalRequest request) {

    Goal saved = (request.type() == null && request.reward() == null)
            ? gamificacionUseCase.asignarMetaComoAdmin(
                    request.userId(),
                    request.title(),
                    request.description(),
                    request.metric(),
                    request.target())
            : gamificacionUseCase.asignarMetaComoAdmin(
                    request.userId(),
                    request.title(),
                    request.description(),
                    request.metric(),
                    request.target(),
                    request.type(),
                    request.reward());

    return ResponseEntity.status(HttpStatus.CREATED).body(saved);
  }

  // DELETE /api/gamification/admin/goals/{id} (solo ADMIN)
  @DeleteMapping("/admin/goals/{id}")
  @PreAuthorize("hasRole('ADMIN')")
  public ResponseEntity<Void> eliminarMetaComoAdmin(@PathVariable UUID id) {
    gamificacionUseCase.eliminarMetaComoAdmin(id);
    return ResponseEntity.noContent().build();
  }
}
