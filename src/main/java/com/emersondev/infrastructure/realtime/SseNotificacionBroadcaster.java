package com.emersondev.infrastructure.realtime;

import com.emersondev.application.port.NotificacionRealtimePort;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.infrastructure.web.dto.response.NotificacionResponse;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class SseNotificacionBroadcaster implements NotificacionRealtimePort {

  private static final long HEARTBEAT_SECONDS = 25L;

  private record ClientSubscription(UUID userId, boolean isAdmin, SseEmitter emitter) {
  }

  private final List<ClientSubscription> subscribers = new CopyOnWriteArrayList<>();
  private final ScheduledExecutorService heartbeatScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
    Thread t = new Thread(r, "denraf-sse-heartbeat");
    t.setDaemon(true);
    return t;
  });

  public SseNotificacionBroadcaster() {
    heartbeatScheduler.scheduleAtFixedRate(
            this::sendHeartbeats,
            HEARTBEAT_SECONDS,
            HEARTBEAT_SECONDS,
            TimeUnit.SECONDS);
  }

  public SseEmitter subscribe(UUID userId, boolean isAdmin) {
    SseEmitter emitter = new SseEmitter(0L);
    ClientSubscription sub = new ClientSubscription(userId, isAdmin, emitter);
    subscribers.add(sub);

    Runnable cleanup = () -> subscribers.remove(sub);
    emitter.onCompletion(cleanup);
    emitter.onTimeout(() -> {
      cleanup.run();
      emitter.complete();
    });
    emitter.onError(ex -> cleanup.run());

    try {
      emitter.send(SseEmitter.event().name("connected").data("ok"));
    } catch (IOException ex) {
      cleanup.run();
      emitter.completeWithError(ex);
    }

    return emitter;
  }

  @Override
  public void publish(Notificacion notificacion) {
    if (notificacion == null || subscribers.isEmpty()) {
      return;
    }

    NotificacionResponse payload = NotificacionResponse.fromDomain(notificacion);
    String eventId = notificacion.getId() != null ? notificacion.getId().toString() : null;

    for (ClientSubscription sub : subscribers) {
      if (!notificacion.esVisiblePara(sub.userId(), sub.isAdmin())) {
        continue;
      }
      try {
        SseEmitter.SseEventBuilder builder = SseEmitter.event()
                .name("notification")
                .data(payload, MediaType.APPLICATION_JSON);
        if (eventId != null) {
          builder.id(eventId);
        }
        sub.emitter().send(builder);
      } catch (Exception ex) {
        subscribers.remove(sub);
        log.debug("Desconectando suscriptor SSE inactivo para usuario {}", sub.userId());
      }
    }
  }

  private void sendHeartbeats() {
    if (subscribers.isEmpty()) return;
    for (ClientSubscription sub : subscribers) {
      try {
        sub.emitter().send(SseEmitter.event().comment("ping"));
      } catch (Exception ex) {
        subscribers.remove(sub);
      }
    }
  }

  @EventListener(ContextClosedEvent.class)
  @PreDestroy
  public void shutdown() {
    heartbeatScheduler.shutdownNow();
    for (ClientSubscription sub : subscribers) {
      try {
        sub.emitter().complete();
      } catch (Exception ignored) {
      }
    }
    subscribers.clear();
  }
}
