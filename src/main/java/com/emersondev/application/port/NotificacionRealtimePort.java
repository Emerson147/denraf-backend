package com.emersondev.application.port;

import com.emersondev.domain.model.Notificacion;

public interface NotificacionRealtimePort {

  void publish(Notificacion notificacion);
}
