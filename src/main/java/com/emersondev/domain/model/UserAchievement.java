package com.emersondev.domain.model;

import java.time.LocalDateTime;
import java.util.UUID;

public class UserAchievement {

  private UUID id;
  private UUID userId;
  private UUID achievementId;
  private String achievementKey;
  private String title;
  private String description;
  private String icon;
  private String category;
  private String tier;
  private Integer requirement;
  private Integer points;
  private Integer progress;
  private boolean unlocked;
  private LocalDateTime unlockedAt;

  public UserAchievement() {}

  // Regla de negocio
  public boolean puedeDesbloquear() {
    return !this.unlocked &&
            this.progress != null &&
            this.requirement != null &&
            this.progress >= this.requirement;
  }

  public void desbloquear() {
    this.unlocked = true;
    this.unlockedAt = LocalDateTime.now();
  }

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

  public UUID getUserId() { return userId; }
  public void setUserId(UUID userId) { this.userId = userId; }

  public UUID getAchievementId() { return achievementId; }
  public void setAchievementId(UUID a) { this.achievementId = a; }

  public String getAchievementKey() { return achievementKey; }
  public void setAchievementKey(String k) { this.achievementKey = k; }

  public String getTitle() { return title; }
  public void setTitle(String title) { this.title = title; }

  public String getDescription() { return description; }
  public void setDescription(String d) { this.description = d; }

  public String getIcon() { return icon; }
  public void setIcon(String icon) { this.icon = icon; }

  public String getCategory() { return category; }
  public void setCategory(String category) { this.category = category; }

  public String getTier() { return tier; }
  public void setTier(String tier) { this.tier = tier; }

  public Integer getRequirement() { return requirement; }
  public void setRequirement(Integer r) { this.requirement = r; }

  public Integer getPoints() { return points; }
  public void setPoints(Integer points) { this.points = points; }

  public Integer getProgress() { return progress; }
  public void setProgress(Integer progress) { this.progress = progress; }

  public boolean isUnlocked() { return unlocked; }
  public void setUnlocked(boolean unlocked) { this.unlocked = unlocked; }

  public LocalDateTime getUnlockedAt() { return unlockedAt; }
  public void setUnlockedAt(LocalDateTime u) { this.unlockedAt = u; }
}