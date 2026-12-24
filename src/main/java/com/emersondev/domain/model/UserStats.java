package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserStats {

  private UUID id;
  private UUID userId;
  private Integer totalPoints;
  private Integer level;
  private Integer currentStreak;
  private Integer longestStreak;
  private Integer totalSalesCompleted;
  private BigDecimal totalRevenueGenerated;
  private Long version;
  private LocalDateTime joinedAt;

  public void recalcularNivel() {
    int points = this.totalPoints != null ? this.totalPoints : 0;
    this.level = (points / 500) + 1;
  }

  public void agregarPuntos(int puntos) {
    this.totalPoints = (this.totalPoints != null ? this.totalPoints : 0) + puntos;
    recalcularNivel();
  }

  public int puntosParaSiguienteNivel() {
    int currentLevel = this.level != null ? this.level : 1;
    int points = this.totalPoints != null ? this.totalPoints : 0;
    return (currentLevel * 500) - points;
  }
}
