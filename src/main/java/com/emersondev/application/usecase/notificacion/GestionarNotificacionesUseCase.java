package com.emersondev.application.usecase.notificacion;

import com.emersondev.application.port.NotificacionRealtimePort;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.repository.NotificacionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class GestionarNotificacionesUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final int DEFAULT_LIMIT = 60;

  private final NotificacionRepository notificacionRepository;
  private final NotificacionRealtimePort realtimePort;

  @Transactional(readOnly = true)
  public List<Notificacion> listar(UUID userId, boolean isAdmin, Integer limit) {
    int maxItems = (limit != null && limit > 0 && limit <= 100) ? limit : DEFAULT_LIMIT;
    return notificacionRepository.findVisibleFor(userId, isAdmin, maxItems);
  }

  @Transactional
  public Notificacion emitir(Notificacion nueva) {
    if (nueva == null) {
      throw new IllegalArgumentException("La notificacion no puede ser nula");
    }

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);

    if (nueva.getDedupeKey() != null && !nueva.getDedupeKey().isBlank()) {
      Optional<Notificacion> existenteOpt = notificacionRepository.findByDedupeKey(nueva.getDedupeKey());
      if (existenteOpt.isPresent()) {
        Notificacion existente = existenteOpt.get();
        boolean cambioContenido =
                !Objects.equals(existente.getTitle(), nueva.getTitle())
                        || !Objects.equals(existente.getMessage(), nueva.getMessage())
                        || !Objects.equals(existente.getType(), nueva.getType())
                        || !Objects.equals(existente.getPriority(), nueva.getPriority());

        if (!cambioContenido) {
          return existente;
        }

        existente.setType(nueva.getType());
        existente.setPriority(nueva.getPriority());
        existente.setCategory(nueva.getCategory());
        existente.setTitle(nueva.getTitle());
        existente.setMessage(nueva.getMessage());
        existente.setIcon(nueva.getIcon());
        existente.setActionLabel(nueva.getActionLabel());
        existente.setActionRoute(nueva.getActionRoute());
        existente.setTargetRole(nueva.getTargetRole() != null ? nueva.getTargetRole() : "ALL");
        existente.setTargetUserId(nueva.getTargetUserId());
        existente.setRead(false);
        existente.setCreatedAt(ahora);

        Notificacion actualizada = notificacionRepository.save(existente);
        realtimePort.publish(actualizada);
        return actualizada;
      }
    }

    if (nueva.getTargetRole() == null || nueva.getTargetRole().isBlank()) {
      nueva.setTargetRole("ALL");
    }
    nueva.setRead(false);
    nueva.setCreatedAt(ahora);

    Notificacion guardada = notificacionRepository.save(nueva);
    realtimePort.publish(guardada);
    log.debug("Notificacion en tiempo real emitida: {} [{}]", guardada.getTitle(), guardada.getCategory());
    return guardada;
  }

  @Transactional
  public Optional<Notificacion> marcarLeida(UUID id, boolean read, UUID userId, boolean isAdmin) {
    return notificacionRepository.findById(id)
            .filter(n -> n.esVisiblePara(userId, isAdmin))
            .map(n -> {
              n.setRead(read);
              return notificacionRepository.save(n);
            });
  }

  @Transactional
  public void marcarTodasLeidas(UUID userId, boolean isAdmin) {
    notificacionRepository.markAllReadFor(userId, isAdmin);
  }

  @Transactional
  public boolean eliminar(UUID id, UUID userId, boolean isAdmin) {
    Optional<Notificacion> existente = notificacionRepository.findById(id)
            .filter(n -> n.esVisiblePara(userId, isAdmin));
    if (existente.isEmpty()) {
      return false;
    }
    notificacionRepository.deleteById(id);
    return true;
  }

  @Transactional
  public void limpiarLeidas(UUID userId, boolean isAdmin) {
    notificacionRepository.deleteReadFor(userId, isAdmin);
  }

  @Transactional
  public void vaciarTodas(UUID userId, boolean isAdmin) {
    notificacionRepository.deleteAllFor(userId, isAdmin);
  }
}
