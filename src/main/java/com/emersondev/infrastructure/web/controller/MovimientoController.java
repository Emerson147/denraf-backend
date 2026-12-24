package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.movimiento.ObtenerMovimientosUseCase;
import com.emersondev.application.usecase.movimiento.RegistrarMovimientoUseCase;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.dto.request.MovimientoRequest;
import com.emersondev.infrastructure.web.dto.response.MovimientoResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.UUID;

@RestController
@RequestMapping("/api/movimientos")
@RequiredArgsConstructor
public class MovimientoController {

  private final RegistrarMovimientoUseCase registrarUseCase;
  private final ObtenerMovimientosUseCase obtenerUseCase;
  private final UsuarioRepository usuarioRepository;

  // POST /api/movimientos
  @PostMapping
  public ResponseEntity<MovimientoResponse> registrar(
          @Valid @RequestBody MovimientoRequest request,
          @AuthenticationPrincipal UserDetails userDetails) {

    MovimientoInventario movimiento = toDomain(request);
    if (userDetails != null) {
      Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
              .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));
      movimiento.setCreatedBy(usuario.getNombre() != null && !usuario.getNombre().isBlank()
              ? usuario.getNombre()
              : usuario.getEmail());
    }

    MovimientoInventario registrado = registrarUseCase.ejecutar(movimiento);

    return ResponseEntity.status(HttpStatus.CREATED)
            .body(toResponse(registrado));
  }

  // GET /api/movimientos
  @GetMapping
  public ResponseEntity<Page<MovimientoResponse>> obtenerTodos(
          @RequestParam(required = false) String type,
          @RequestParam(required = false) UUID productId,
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

    Page<MovimientoInventario> movimientos;

    if (type != null) {
      movimientos = obtenerUseCase.obtenerPorTipoPaginado(type, pageable);
    } else {
      movimientos = obtenerUseCase.obtenerTodosPaginado(pageable);
    }

    return ResponseEntity.ok(movimientos.map(this::toResponse));
  }

  private MovimientoInventario toDomain(MovimientoRequest request) {
    MovimientoInventario m = new MovimientoInventario();
    m.setType(request.getType());
    m.setProductId(request.getProductId());
    m.setVarianteId(request.getVarianteId());
    m.setQuantity(request.getQuantity());
    m.setReason(request.getReason());
    m.setSupplier(request.getSupplier());
    m.setInvoice(request.getInvoice());
    m.setUnitCost(request.getUnitCost());
    m.setNotes(request.getNotes());
    return m;
  }

  private MovimientoResponse toResponse(MovimientoInventario m) {
    MovimientoResponse r = new MovimientoResponse();
    r.setId(m.getId());
    r.setMovementNumber(m.getMovementNumber());
    r.setType(m.getType());
    r.setProductId(m.getProductId());
    r.setVarianteId(m.getVarianteId());
    r.setProductName(m.getProductName());
    r.setQuantity(m.getQuantity());
    r.setQuantityBefore(m.getQuantityBefore());
    r.setQuantityAfter(m.getQuantityAfter());
    r.setReason(m.getReason());
    r.setSupplier(m.getSupplier());
    r.setInvoice(m.getInvoice());
    r.setUnitCost(m.getUnitCost());
    r.setTotalCost(m.getTotalCost());
    r.setCreatedBy(m.getCreatedBy());
    r.setNotes(m.getNotes());
    r.setCreatedAt(m.getCreatedAt());
    return r;
  }
}
