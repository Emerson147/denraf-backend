package com.emersondev.application.usecase.venta;

import com.emersondev.application.usecase.notificacion.GestionarNotificacionesUseCase;
import com.emersondev.domain.model.Goal;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.repository.GoalRepository;
import com.emersondev.domain.service.GamificationDomainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class GamificationVentaEventListener {

  private final GamificationDomainService gamificationDomainService;
  private final GoalRepository goalRepository;
  private final GestionarNotificacionesUseCase notificacionesUseCase;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onVentaRegistrada(VentaRegistradaEvent event) {
    if (event.vendedorId() == null) {
      return;
    }
    try {
      Set<UUID> metasActivasAntes = goalRepository.findByUserIdAndStatus(event.vendedorId(), "active")
              .stream()
              .map(Goal::getId)
              .collect(Collectors.toSet());

      gamificationDomainService.verificarLogros(event.vendedorId(), event.venta());

      if (!metasActivasAntes.isEmpty()) {
        List<Goal> completadas = goalRepository.findByUserIdAndStatus(event.vendedorId(), "completed");
        for (Goal meta : completadas) {
          if (metasActivasAntes.contains(meta.getId())) {
            notificacionesUseCase.emitir(Notificacion.builder()
                    .type("success")
                    .priority("important")
                    .category("goals")
                    .title("Meta alcanzada")
                    .message("\"" + meta.getTitle() + "\" acaba de completarse al 100%")
                    .icon("emoji_events")
                    .actionLabel("Ver metas")
                    .actionRoute("/goals")
                    .targetRole("ADMIN")
                    .dedupeKey("goal-completed-" + meta.getId())
                    .build());
          }
        }
      }
    } catch (Exception ex) {
      log.warn("Error procesando gamificacion post-commit para venta {}: {}",
              event.venta().getSaleNumber(), ex.getMessage());
    }
  }
}
