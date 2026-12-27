package com.emersondev.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "notificaciones")
public class NotificacionEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, length = 20)
  private String type;

  @Column(nullable = false, length = 20)
  private String priority;

  @Column(nullable = false, length = 30)
  private String category;

  @Column(nullable = false, length = 180)
  private String title;

  @Column(nullable = false, length = 500)
  private String message;

  @Column(length = 60)
  private String icon;

  @Column(name = "action_label", length = 80)
  private String actionLabel;

  @Column(name = "action_route", length = 180)
  private String actionRoute;

  @Column(name = "target_role", nullable = false, length = 20)
  private String targetRole;

  @Column(name = "target_user_id")
  private UUID targetUserId;

  @Column(name = "dedupe_key", length = 160)
  private String dedupeKey;

  @Column(name = "leida", nullable = false)
  private boolean read;

  @Column(name = "created_at", nullable = false)
  private LocalDateTime createdAt;
}
