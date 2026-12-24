package com.emersondev.application.usecase.venta;

import com.emersondev.domain.service.GamificationDomainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class GamificationVentaEventListener {

  private final GamificationDomainService gamificationDomainService;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onVentaRegistrada(VentaRegistradaEvent event) {
    if (event.vendedorId() == null) {
      return;
    }
    try {
      gamificationDomainService.verificarLogros(event.vendedorId(), event.venta());
    } catch (Exception ex) {
      log.warn("Error procesando gamificacion post-commit para venta {}: {}",
              event.venta().getSaleNumber(), ex.getMessage());
    }
  }
}
