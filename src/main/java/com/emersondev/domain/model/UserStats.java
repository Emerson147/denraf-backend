package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class UserStats {

  private UUID id;
  private UUID userId;
  private Integer totalPoints;
  private Integer level;
  private Integer currentStreak;
  private Integer longestStreak;
  private Integer totalSalesCompleted;
  private BigDecimal totalRevenueGenerated;
  private LocalDateTime joinedAt;

  public UserStats() {}

  // Regla de negocio — calcular nivel
  public void recalcularNivel() {
    this.level = (this.totalPoints / 500) + 1;
  }

  // Regla de negocio — agregar puntos
  public void agregarPuntos(int puntos) {
    this.totalPoints = (this.totalPoints != null
            ? this.totalPoints : 0) + puntos;
    recalcularNivel();
  }

  // Regla de negocio — puntos para siguiente nivel
  public int puntosParaSiguienteNivel() {
    return (this.level * 500) - this.totalPoints;
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public UUID getUserId() { return userId; }
  public void setUserId(UUID userId) { this.userId = userId; }

  public Integer getTotalPoints() { return totalPoints; }
  public void setTotalPoints(Integer t) { this.totalPoints = t; }

  public Integer getLevel() { return level; }
  public void setLevel(Integer level) { this.level = level; }

  public Integer getCurrentStreak() { return currentStreak; }
  public void setCurrentStreak(Integer c) { this.currentStreak = c; }

  public Integer getLongestStreak() { return longestStreak; }
  public void setLongestStreak(Integer l) { this.longestStreak = l; }

  public Integer getTotalSalesCompleted() { return totalSalesCompleted; }
  public void setTotalSalesCompleted(Integer t) {
    this.totalSalesCompleted = t; }

  public BigDecimal getTotalRevenueGenerated() {
    return totalRevenueGenerated; }
  public void setTotalRevenueGenerated(BigDecimal t) {
    this.totalRevenueGenerated = t; }

  public LocalDateTime getJoinedAt() { return joinedAt; }
  public void setJoinedAt(LocalDateTime j) { this.joinedAt = j; }
}