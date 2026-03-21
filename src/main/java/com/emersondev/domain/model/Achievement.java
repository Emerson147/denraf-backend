package com.emersondev.domain.model;

import java.util.UUID;

public class Achievement {

  private UUID id;
  private String achievementKey; // ach-first-sale, ach-10-sales, etc
  private String title;
  private String description;
  private String icon;
  private String category; // sales, revenue, streak, special
  private String tier;     // bronze, silver, gold, platinum
  private Integer requirement;
  private Integer points;

  public Achievement() {}

  public UUID getId() { return id; }
  public void setId(UUID id) { this.id = id; }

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
}