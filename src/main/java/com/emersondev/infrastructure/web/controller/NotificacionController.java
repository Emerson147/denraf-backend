package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.notificacion.GestionarNotificacionesUseCase;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.realtime.SseNotificacionBroadcaster;
import com.emersondev.infrastructure.web.dto.response.NotificacionResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/notificaciones")
@RequiredArgsConstructor
public class NotificacionController {

  private final GestionarNotificacionesUseCase notificacionesUseCase;
  private final SseNotificacionBroadcaster broadcaster;
  private final UsuarioRepository usuarioRepository;

  @GetMapping
  public ResponseEntity<List<NotificacionResponse>> listar(
          @AuthenticationPrincipal UserDetails userDetails,
          @RequestParam(required = false, defaultValue = "60") Integer limit) {
    Usuario usuario = resolveUsuario(userDetails);
    List<NotificacionResponse> response = notificacionesUseCase
            .listar(usuario.getId(), isAdmin(usuario), limit)
            .stream()
            .map(NotificacionResponse::fromDomain)
            .toList();
    return ResponseEntity.ok(response);
  }

  @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
  public SseEmitter stream(@AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    return broadcaster.subscribe(usuario.getId(), isAdmin(usuario));
  }

  @PatchMapping("/{id}/read")
  public ResponseEntity<NotificacionResponse> marcarLeida(
          @PathVariable UUID id,
          @RequestParam(defaultValue = "true") boolean read,
          @AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    return notificacionesUseCase.marcarLeida(id, read, usuario.getId(), isAdmin(usuario))
            .map(NotificacionResponse::fromDomain)
            .map(ResponseEntity::ok)
            .orElseGet(() -> ResponseEntity.notFound().build());
  }

  @PatchMapping("/read-all")
  public ResponseEntity<Void> marcarTodasLeidas(@AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    notificacionesUseCase.marcarTodasLeidas(usuario.getId(), isAdmin(usuario));
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> eliminar(
          @PathVariable UUID id,
          @AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    boolean deleted = notificacionesUseCase.eliminar(id, usuario.getId(), isAdmin(usuario));
    return deleted ? ResponseEntity.noContent().build() : ResponseEntity.notFound().build();
  }

  @DeleteMapping("/read")
  public ResponseEntity<Void> limpiarLeidas(@AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    notificacionesUseCase.limpiarLeidas(usuario.getId(), isAdmin(usuario));
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping
  public ResponseEntity<Void> vaciarTodas(@AuthenticationPrincipal UserDetails userDetails) {
    Usuario usuario = resolveUsuario(userDetails);
    notificacionesUseCase.vaciarTodas(usuario.getId(), isAdmin(usuario));
    return ResponseEntity.noContent().build();
  }

  private Usuario resolveUsuario(UserDetails userDetails) {
    if (userDetails == null) {
      throw new UsuarioNotFoundException("Usuario no autenticado");
    }
    return usuarioRepository.findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));
  }

  private boolean isAdmin(Usuario usuario) {
    return usuario.getRol() != null && "ADMIN".equalsIgnoreCase(usuario.getRol());
  }
}
