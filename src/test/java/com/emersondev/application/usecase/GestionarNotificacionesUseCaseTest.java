package com.emersondev.application.usecase;

import com.emersondev.application.port.NotificacionRealtimePort;
import com.emersondev.application.usecase.notificacion.GestionarNotificacionesUseCase;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.repository.NotificacionRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("GestionarNotificacionesUseCase — Emision en tiempo real, dedupe y visibilidad")
class GestionarNotificacionesUseCaseTest {

  @Mock
  private NotificacionRepository notificacionRepository;

  @Mock
  private NotificacionRealtimePort realtimePort;

  @InjectMocks
  private GestionarNotificacionesUseCase useCase;

  @Test
  @DisplayName("Emitir notificacion nueva la persiste y publica en el canal tiempo real")
  void emitirNueva_persisteYPublica() {
    Notificacion nueva = Notificacion.builder()
            .type("success")
            .priority("info")
            .category("sales")
            .title("Venta registrada")
            .message("VENTA-0001 por S/ 120.00")
            .targetRole("ADMIN")
            .dedupeKey("sale-created-VENTA-0001")
            .build();

    when(notificacionRepository.findByDedupeKey("sale-created-VENTA-0001")).thenReturn(Optional.empty());
    when(notificacionRepository.save(any(Notificacion.class))).thenAnswer(inv -> {
      Notificacion n = inv.getArgument(0);
      n.setId(UUID.randomUUID());
      return n;
    });

    Notificacion resultado = useCase.emitir(nueva);

    assertThat(resultado.getId()).isNotNull();
    assertThat(resultado.isRead()).isFalse();
    assertThat(resultado.getCreatedAt()).isNotNull();
    verify(notificacionRepository).save(any(Notificacion.class));
    verify(realtimePort).publish(resultado);
  }

  @Test
  @DisplayName("Emitir notificacion identica con mismo dedupeKey no duplica ni re-publica")
  void emitirDuplicadaSinCambios_noReemite() {
    Notificacion existente = Notificacion.builder()
            .id(UUID.randomUUID())
            .type("warning")
            .priority("important")
            .category("stock")
            .title("Stock bajo")
            .message("Polo bajo a 3 u.")
            .dedupeKey("stock-low-1")
            .read(true)
            .build();

    when(notificacionRepository.findByDedupeKey("stock-low-1")).thenReturn(Optional.of(existente));

    Notificacion resultado = useCase.emitir(Notificacion.builder()
            .type("warning")
            .priority("important")
            .category("stock")
            .title("Stock bajo")
            .message("Polo bajo a 3 u.")
            .dedupeKey("stock-low-1")
            .build());

    assertThat(resultado).isSameAs(existente);
    verify(notificacionRepository, never()).save(any());
    verify(realtimePort, never()).publish(any());
  }

  @Test
  @DisplayName("Visibilidad RBAC: ADMIN ve todo y VENDOR solo ALL dirigidas a todos o a si mismo")
  void visibilidadPorRol_respetaRbac() {
    UUID adminId = UUID.randomUUID();
    UUID vendorId = UUID.randomUUID();
    UUID otherVendorId = UUID.randomUUID();

    Notificacion soloAdmin = Notificacion.builder().targetRole("ADMIN").build();
    Notificacion stockGeneral = Notificacion.builder().targetRole("ALL").build();
    Notificacion metaVendor = Notificacion.builder().targetRole("ALL").targetUserId(vendorId).build();

    assertThat(soloAdmin.esVisiblePara(adminId, true)).isTrue();
    assertThat(soloAdmin.esVisiblePara(vendorId, false)).isFalse();
    assertThat(stockGeneral.esVisiblePara(vendorId, false)).isTrue();
    assertThat(metaVendor.esVisiblePara(vendorId, false)).isTrue();
    assertThat(metaVendor.esVisiblePara(otherVendorId, false)).isFalse();
  }
}
