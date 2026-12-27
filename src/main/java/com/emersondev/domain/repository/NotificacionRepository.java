package com.emersondev.domain.repository;

import com.emersondev.domain.model.Notificacion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificacionRepository {

  Notificacion save(Notificacion notificacion);

  Optional<Notificacion> findById(UUID id);

  Optional<Notificacion> findByDedupeKey(String dedupeKey);

  List<Notificacion> findVisibleFor(UUID userId, boolean isAdmin, int limit);

  void markAllReadFor(UUID userId, boolean isAdmin);

  void deleteById(UUID id);

  void deleteReadFor(UUID userId, boolean isAdmin);

  void deleteAllFor(UUID userId, boolean isAdmin);
}
