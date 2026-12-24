package com.emersondev.config;

import com.emersondev.domain.repository.AchievementRepository;
import com.emersondev.domain.repository.GoalRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.UserStatsRepository;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.domain.service.GamificationDomainService;
import com.emersondev.domain.service.LiquidacionService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class DomainServiceConfig {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  @Bean
  public Clock denrafClock() {
    return Clock.system(ZONA_PERU);
  }

  @Bean
  public LiquidacionService liquidacionService(
          ProductoRepository productoRepository,
          VentaRepository ventaRepository,
          Clock denrafClock) {
    return new LiquidacionService(productoRepository, ventaRepository, denrafClock);
  }

  @Bean
  public GamificationDomainService gamificationDomainService(
          AchievementRepository achievementRepository,
          UserStatsRepository userStatsRepository,
          GoalRepository goalRepository,
          VentaRepository ventaRepository,
          Clock denrafClock) {
    return new GamificationDomainService(
            achievementRepository,
            userStatsRepository,
            goalRepository,
            ventaRepository,
            denrafClock);
  }
}
