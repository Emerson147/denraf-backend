package com.emersondev.infrastructure.persistence.repository;

import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.repository.NotificacionRepository;
import com.emersondev.infrastructure.persistence.entity.NotificacionEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class NotificacionRepositoryAdapter implements NotificacionRepository {

  private final NotificacionJpaRepository jpaRepository;

  @Override
  public Notificacion save(Notificacion n) {
    return toDomain(jpaRepository.save(toEntity(n)));
  }

  @Override
  public Optional<Notificacion> findById(UUID id) {
    return jpaRepository.findById(id).map(this::toDomain);
  }

  @Override
  public Optional<Notificacion> findByDedupeKey(String dedupeKey) {
    return jpaRepository.findFirstByDedupeKeyOrderByCreatedAtDesc(dedupeKey)
            .map(this::toDomain);
  }

  @Override
  public List<Notificacion> findVisibleFor(UUID userId, boolean isAdmin, int limit) {
    return jpaRepository.findVisibleFor(userId, isAdmin, PageRequest.of(0, limit))
            .stream()
            .map(this::toDomain)
            .toList();
  }

  @Override
  public void markAllReadFor(UUID userId, boolean isAdmin) {
    jpaRepository.markAllReadFor(userId, isAdmin);
  }

  @Override
  public void deleteById(UUID id) {
    jpaRepository.deleteById(id);
  }

  @Override
  public void deleteReadFor(UUID userId, boolean isAdmin) {
    jpaRepository.deleteReadFor(userId, isAdmin);
  }

  @Override
  public void deleteAllFor(UUID userId, boolean isAdmin) {
    jpaRepository.deleteAllFor(userId, isAdmin);
  }

  private NotificacionEntity toEntity(Notificacion n) {
    return new NotificacionEntity(
            n.getId(),
            n.getType(),
            n.getPriority(),
            n.getCategory(),
            n.getTitle(),
            n.getMessage(),
            n.getIcon(),
            n.getActionLabel(),
            n.getActionRoute(),
            n.getTargetRole() != null ? n.getTargetRole() : "ALL",
            n.getTargetUserId(),
            n.getDedupeKey(),
            n.isRead(),
            n.getCreatedAt()
    );
  }

  private Notificacion toDomain(NotificacionEntity e) {
    return Notificacion.builder()
            .id(e.getId())
            .type(e.getType())
            .priority(e.getPriority())
            .category(e.getCategory())
            .title(e.getTitle())
            .message(e.getMessage())
            .icon(e.getIcon())
            .actionLabel(e.getActionLabel())
            .actionRoute(e.getActionRoute())
            .targetRole(e.getTargetRole())
            .targetUserId(e.getTargetUserId())
            .dedupeKey(e.getDedupeKey())
            .read(e.isRead())
            .createdAt(e.getCreatedAt())
            .build();
  }
}
