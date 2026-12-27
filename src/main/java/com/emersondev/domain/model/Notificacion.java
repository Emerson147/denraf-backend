package com.emersondev.domain.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Notificacion {

  private UUID id;
  private String type;        // info | success | warning | error
  private String priority;    // critical | important | info
  private String category;    // stock | sales | goals | system
  private String title;
  private String message;
  private String icon;
  private String actionLabel;
  private String actionRoute;
  private String targetRole;  // ALL | ADMIN
  private UUID targetUserId;
  private String dedupeKey;
  private boolean read;
  private LocalDateTime createdAt;

  public boolean esVisiblePara(UUID userId, boolean isAdmin) {
    if (isAdmin) {
      return targetUserId == null || targetUserId.equals(userId);
    }
    if (!"ALL".equalsIgnoreCase(targetRole)) {
      return false;
    }
    return targetUserId == null || targetUserId.equals(userId);
  }
}
