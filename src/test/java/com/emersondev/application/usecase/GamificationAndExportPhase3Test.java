package com.emersondev.application.usecase;

import com.emersondev.application.usecase.gamification.GestionarGamificacionUseCase;
import com.emersondev.application.usecase.gamification.GestionarGamificacionUseCase.LeaderboardEntry;
import com.emersondev.domain.model.Achievement;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.UserAchievement;
import com.emersondev.domain.model.UserStats;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.AchievementRepository;
import com.emersondev.domain.repository.GoalRepository;
import com.emersondev.domain.repository.UserStatsRepository;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.domain.service.GamificationDomainService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Fase 3 — Gamification con consulta acotada, inicializacion batch y leaderboard O(1)")
class GamificationAndExportPhase3Test {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final Clock FIXED_CLOCK = Clock.fixed(
          Instant.parse("2026-10-15T14:30:00Z"), // 2026-10-15 09:30 America/Lima
          ZONA_PERU);

  @Mock
  private AchievementRepository achievementRepository;

  @Mock
  private UserStatsRepository userStatsRepository;

  @Mock
  private GoalRepository goalRepository;

  @Mock
  private VentaRepository ventaRepository;

  @Mock
  private UsuarioRepository usuarioRepository;

  @Test
  @DisplayName("GamificationDomainService usa consulta por vendedor, persiste solo logros modificados y guarda UserStats una sola vez")
  void verificarLogros_consultaAcotadaYEscriturasMinimas() {
    GamificationDomainService service = new GamificationDomainService(
            achievementRepository, userStatsRepository, goalRepository, ventaRepository, FIXED_CLOCK);

    UUID userId = UUID.randomUUID();
    Venta venta = new Venta();
    venta.setId(UUID.randomUUID());
    venta.setVendedorId(userId);
    venta.setStatus("completed");
    venta.setTotal(new BigDecimal("250.00"));
    venta.setCreatedAt(LocalDateTime.now(FIXED_CLOCK));

    UserAchievement primeraVenta = crearUserAchievement(userId, "ach-first-sale", 1, 50, 0, false);
    UserAchievement ventaGrande = crearUserAchievement(userId, "ach-big-sale", 1, 150, 0, false);
    UserAchievement rachaSinCambio = crearUserAchievement(userId, "ach-streak-7", 7, 200, 1, false);
    UserAchievement yaDesbloqueado = crearUserAchievement(userId, "ach-early-bird", 1, 50, 1, true);

    UserStats statsExistentes = new UserStats();
    statsExistentes.setUserId(userId);
    statsExistentes.setTotalPoints(100);
    statsExistentes.setLevel(1);
    statsExistentes.setLongestStreak(0);

    when(ventaRepository.findCompletedByVendedorOrUserId(userId)).thenReturn(List.of(venta));
    when(achievementRepository.findByUserId(userId))
            .thenReturn(List.of(primeraVenta, ventaGrande, rachaSinCambio, yaDesbloqueado));
    when(userStatsRepository.findByUserId(userId)).thenReturn(Optional.of(statsExistentes));
    when(goalRepository.findByUserIdAndStatus(userId, "active")).thenReturn(List.of());

    service.verificarLogros(userId, venta);

    // Nunca hace full-table scan de todas las ventas
    verify(ventaRepository, times(1)).findCompletedByVendedorOrUserId(userId);
    verify(ventaRepository, never()).findByStatus("completed");

    // Solo guarda los 2 logros que cambiaron (no rachaSinCambio ni yaDesbloqueado)
    verify(achievementRepository, times(2)).saveUserAchievement(any(UserAchievement.class));
    assertThat(primeraVenta.isUnlocked()).isTrue();
    assertThat(ventaGrande.isUnlocked()).isTrue();

    // UserStats se guarda UNA sola vez con todos los puntos acumulados (100 + 50 + 150 = 300)
    verify(userStatsRepository, times(1)).save(statsExistentes);
    assertThat(statsExistentes.getTotalPoints()).isEqualTo(300);
    assertThat(statsExistentes.getTotalSalesCompleted()).isEqualTo(1);
    assertThat(statsExistentes.getCurrentStreak()).isEqualTo(1);
  }

  @Test
  @DisplayName("inicializarLogrosUsuario usa carga batch de claves y fija fin de meta mensual a las 23:59:59")
  void inicializarLogrosUsuario_evitaNPlusOneYCorrigeFinDeMes() {
    GamificationDomainService service = new GamificationDomainService(
            achievementRepository, userStatsRepository, goalRepository, ventaRepository, FIXED_CLOCK);

    UUID userId = UUID.randomUUID();
    Achievement a1 = new Achievement();
    a1.setId(UUID.randomUUID());
    a1.setAchievementKey("ach-first-sale");
    a1.setRequirement(1);
    a1.setPoints(50);

    Achievement a2 = new Achievement();
    a2.setId(UUID.randomUUID());
    a2.setAchievementKey("ach-big-sale");
    a2.setRequirement(1);
    a2.setPoints(150);

    UserAchievement yaExistente = crearUserAchievement(userId, "ach-first-sale", 1, 50, 0, false);

    when(achievementRepository.findAll()).thenReturn(List.of(a1, a2));
    when(achievementRepository.findByUserId(userId)).thenReturn(List.of(yaExistente));
    when(userStatsRepository.findByUserId(userId)).thenReturn(Optional.empty());
    when(userStatsRepository.save(any(UserStats.class))).thenAnswer(inv -> inv.getArgument(0));
    when(goalRepository.findByUserIdAndStatus(userId, "active")).thenReturn(List.of());
    when(goalRepository.save(any(Goal.class))).thenAnswer(inv -> inv.getArgument(0));

    service.inicializarLogrosUsuario(userId);

    verify(achievementRepository, never()).findByUserIdAndKey(any(), any());
    verify(achievementRepository, times(1)).saveUserAchievement(any(UserAchievement.class));

    ArgumentCaptor<Goal> goalCaptor = ArgumentCaptor.forClass(Goal.class);
    verify(goalRepository, times(2)).save(goalCaptor.capture());
    Goal mensual = goalCaptor.getAllValues().stream()
            .filter(g -> "monthly".equals(g.getType()))
            .findFirst()
            .orElseThrow();
    assertThat(mensual.getEndDate().toLocalTime()).isEqualTo(LocalTime.of(23, 59, 59));
  }

  @Test
  @DisplayName("Leaderboard resuelve el ranking en 3 consultas fijas (sin N+1 por usuario)")
  void leaderboard_ejecutaTresConsultasFijasYOrdenaPorPuntos() {
    GamificationDomainService domainService = new GamificationDomainService(
            achievementRepository, userStatsRepository, goalRepository, ventaRepository, FIXED_CLOCK);
    GestionarGamificacionUseCase useCase = new GestionarGamificacionUseCase(
            domainService, achievementRepository, userStatsRepository, goalRepository, usuarioRepository);

    UUID u1Id = UUID.randomUUID();
    UUID u2Id = UUID.randomUUID();
    Usuario u1 = new Usuario(u1Id, "Ana", "ana@denraf.pe", "h", "VENDOR", true, null);
    Usuario u2 = new Usuario(u2Id, "Luis", "luis@denraf.pe", "h", "VENDOR", true, null);

    UserStats s1 = new UserStats(UUID.randomUUID(), u1Id, 150, 1, 2, 3, 4, new BigDecimal("400.00"), 1L, null);
    UserStats s2 = new UserStats(UUID.randomUUID(), u2Id, 600, 2, 5, 5, 12, new BigDecimal("1800.00"), 1L, null);

    when(usuarioRepository.findAllActivos()).thenReturn(List.of(u1, u2));
    when(userStatsRepository.findAll()).thenReturn(List.of(s1, s2));
    when(achievementRepository.countUnlockedByUser()).thenReturn(Map.of(u1Id, 1L, u2Id, 4L));

    List<LeaderboardEntry> ranking = useCase.obtenerLeaderboard();

    assertThat(ranking).hasSize(2);
    assertThat(ranking.get(0).userName()).isEqualTo("Luis");
    assertThat(ranking.get(0).totalPoints()).isEqualTo(600);
    assertThat(ranking.get(0).achievementsCount()).isEqualTo(4L);
    assertThat(ranking.get(1).userName()).isEqualTo("Ana");
    assertThat(ranking.get(1).achievementsCount()).isEqualTo(1L);

    verify(usuarioRepository, times(1)).findAllActivos();
    verify(userStatsRepository, times(1)).findAll();
    verify(achievementRepository, times(1)).countUnlockedByUser();
    verify(userStatsRepository, never()).findByUserId(any());
    verify(achievementRepository, never()).findByUserId(any());
  }

  @Test
  @DisplayName("GestionarGamificacionUseCase devuelve metas activas y completadas, crea con tipo/recompensa y elimina")
  void metas_devuelveHistorialCompletoCreaConTipoYElimina() {
    GamificationDomainService domainService = new GamificationDomainService(
            achievementRepository, userStatsRepository, goalRepository, ventaRepository, FIXED_CLOCK);
    GestionarGamificacionUseCase useCase = new GestionarGamificacionUseCase(
            domainService, achievementRepository, userStatsRepository, goalRepository, usuarioRepository);

    UUID userId = UUID.randomUUID();
    UUID goalId = UUID.randomUUID();
    Usuario user = new Usuario(userId, "Emerson", "admin@denraf.pe", "h", "ADMIN", true, null);

    Goal activa = new Goal();
    activa.setId(goalId);
    activa.setStatus("active");
    Goal completada = new Goal();
    completada.setId(UUID.randomUUID());
    completada.setStatus("completed");

    when(usuarioRepository.findByEmail("admin@denraf.pe")).thenReturn(Optional.of(user));
    when(goalRepository.findByUserIdAndStatus(userId, "active")).thenReturn(List.of(activa));
    when(goalRepository.findByUserId(userId)).thenReturn(List.of(activa, completada));

    List<Goal> metas = useCase.obtenerMetasUsuario("admin@denraf.pe");
    assertThat(metas).hasSize(2);

    when(usuarioRepository.existsById(userId)).thenReturn(true);
    when(goalRepository.save(any(Goal.class))).thenAnswer(inv -> inv.getArgument(0));

    Goal creada = useCase.asignarMetaComoAdmin(
            userId, "Sprint Semanal", "Cerrar 15 ventas", "sales_count", 15, "weekly", "Bono S/ 100");
    assertThat(creada.getType()).isEqualTo("weekly");
    assertThat(creada.getReward()).isEqualTo("Bono S/ 100");

    when(goalRepository.findById(goalId)).thenReturn(Optional.of(activa));
    useCase.eliminarMetaComoAdmin(goalId);
    verify(goalRepository, times(1)).deleteById(goalId);
  }

  private UserAchievement crearUserAchievement(
          UUID userId, String key, int requirement, int points, int progress, boolean unlocked) {
    UserAchievement ua = new UserAchievement();
    ua.setId(UUID.randomUUID());
    ua.setUserId(userId);
    ua.setAchievementKey(key);
    ua.setTitle(key);
    ua.setRequirement(requirement);
    ua.setPoints(points);
    ua.setProgress(progress);
    ua.setUnlocked(unlocked);
    return ua;
  }
}
