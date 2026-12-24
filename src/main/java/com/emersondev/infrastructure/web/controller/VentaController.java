package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.venta.CancelarVentaUseCase;
import com.emersondev.application.usecase.venta.ObtenerVentasUseCase;
import com.emersondev.application.usecase.venta.RegistrarVentaUseCase;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.dto.request.VentaRequest;
import com.emersondev.infrastructure.web.dto.response.VentaResponse;
import com.emersondev.infrastructure.web.mapper.VentaDtoMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {

  private final RegistrarVentaUseCase registrarVentaUseCase;
  private final ObtenerVentasUseCase obtenerVentasUseCase;
  private final CancelarVentaUseCase cancelarVentaUseCase;
  private final VentaDtoMapper mapper;
  private final UsuarioRepository usuarioRepository;

  // POST /api/ventas
  @PostMapping
  public ResponseEntity<VentaResponse> registrar(
          @Valid @RequestBody VentaRequest request,
          @AuthenticationPrincipal UserDetails userDetails) {

    Venta venta = mapper.toDomain(request);

    if (userDetails != null) {
      Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
              .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));
      venta.setVendedorId(usuario.getId());
      venta.setUserId(usuario.getId());
      venta.setCreatedBy(usuario.getNombre() != null && !usuario.getNombre().isBlank()
              ? usuario.getNombre()
              : usuario.getEmail());
    }

    Venta registrada = registrarVentaUseCase.ejecutar(venta);
    return ResponseEntity.status(HttpStatus.CREATED)
            .body(mapper.toResponse(registrada));
  }

  // GET /api/ventas
  @GetMapping
  public ResponseEntity<Page<VentaResponse>> obtenerTodas(
          @RequestParam(required = false) String status,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta,
          @RequestParam(defaultValue = "0") int page,
          @RequestParam(defaultValue = "10") int size,
          @RequestParam(defaultValue = "createdAt") String sortBy,
          @RequestParam(defaultValue = "desc") String sortDir) {

    Pageable pageable = PageRequest.of(page, size,
            sortDir.equalsIgnoreCase("asc")
                    ? Sort.by(sortBy).ascending()
                    : Sort.by(sortBy).descending());

    return ResponseEntity.ok(
            obtenerVentasUseCase
                    .obtenerTodos(status, desde, hasta, pageable)
                    .map(mapper::toResponse));
  }

  // GET /api/ventas/{id}
  @GetMapping("/{id}")
  public ResponseEntity<VentaResponse> obtenerPorId(@PathVariable UUID id) {
    Venta venta = obtenerVentasUseCase.obtenerPorId(id);
    return ResponseEntity.ok(mapper.toResponse(venta));
  }

  // GET /api/ventas/numero/{saleNumber}
  @GetMapping("/numero/{saleNumber}")
  public ResponseEntity<VentaResponse> obtenerPorNumero(
          @PathVariable String saleNumber) {
    Venta venta = obtenerVentasUseCase.obtenerPorNumero(saleNumber);
    return ResponseEntity.ok(mapper.toResponse(venta));
  }

  // POST /api/ventas/{id}/cancelar
  @PostMapping("/{id}/cancelar")
  public ResponseEntity<VentaResponse> cancelar(
          @PathVariable UUID id,
          @AuthenticationPrincipal UserDetails userDetails) {

    boolean isAdmin = userDetails != null && userDetails.getAuthorities().stream()
            .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));

    if (!isAdmin && userDetails != null) {
      Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
              .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));
      Venta venta = obtenerVentasUseCase.obtenerPorId(id);
      if (!usuario.getId().equals(venta.getVendedorId())) {
        throw new AccessDeniedException(
                "Solo un administrador o el vendedor propietario puede cancelar esta venta");
      }
    }

    Venta cancelada = cancelarVentaUseCase.ejecutar(id);
    return ResponseEntity.ok(mapper.toResponse(cancelada));
  }
}
