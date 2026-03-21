package com.emersondev.domain.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public class Goal {

  private UUID id;
  private UUID userId;
  private String title;
  private String description;
  private String type;   // daily, weekly, monthly, custom
  private String metric; // sales_count, revenue, new_customers, avg_ticket
  private Integer target;
  private Integer current;
  private LocalDateTime startDate;
  private LocalDateTime endDate;
  private String status; // active, completed, failed, cancelled
  private String reward;

  public Goal() {}

  // Regla de negocio — calcular porcentaje de progreso
  public double calcularProgreso() {
    if (this.target == null || this.target == 0) return 0;
    return Math.min(
            ((double) this.current / this.target) * 100, 100);
  }

  // Regla de negocio — verificar si completó
  public boolean estaCompleta() {
    return this.current != null &&
            this.target != null &&
            this.current >= this.target;
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public UUID getUserId() { return userId; }
  public void setUserId(UUID userId) { this.userId = userId; }

  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }

  public String getDescription() { return description; }
  public void setDescription(String d) { this.description = d; }

  public String getType() { return type; }
  public void setType(String type) { this.type = type; }

  public String getMetric() { return metric; }
  public void setMetric(String metric) { this.metric = metric; }

  public Integer getTarget() { return target; }
  public void setTarget(Integer target) { this.target = target; }

  public Integer getCurrent() { return current; }
  public void setCurrent(Integer current) { this.current = current; }

  public LocalDateTime getStartDate() { return startDate; }
  public void setStartDate(LocalDateTime s) { this.startDate = s; }

  public LocalDateTime getEndDate() { return endDate; }
  public void setEndDate(LocalDateTime e) { this.endDate = e; }

  public String getStatus() { return status; }
  public void setStatus(String status) { this.status = status; }

  public String getReward() { return reward; }
  public void setReward(String reward) { this.reward = reward; }
}