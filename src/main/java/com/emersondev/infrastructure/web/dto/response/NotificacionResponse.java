package com.emersondev.infrastructure.web.dto.response;

import com.emersondev.domain.model.Notificacion;

import java.time.LocalDateTime;
import java.util.UUID;

public record NotificacionResponse(
        UUID id,
        String type,
        String priority,
        String category,
        String title,
        String message,
        String icon,
        String actionLabel,
        String actionRoute,
        String dedupeKey,
        boolean read,
        LocalDateTime createdAt
) {
  public static NotificacionResponse fromDomain(Notificacion n) {
    return new NotificacionResponse(
            n.getId(),
            n.getType(),
            n.getPriority(),
            n.getCategory(),
            n.getTitle(),
            n.getMessage(),
            n.getIcon(),
            n.getActionLabel(),
            n.getActionRoute(),
            n.getDedupeKey(),
            n.isRead(),
            n.getCreatedAt()
    );
  }
}
