package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.movimiento.ObtenerMovimientosUseCase;
import com.emersondev.application.usecase.movimiento.RegistrarMovimientoUseCase;
import com.emersondev.domain.exception.UsuarioNotFoundException;
import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.model.Usuario;
import com.emersondev.domain.repository.UsuarioRepository;
import com.emersondev.infrastructure.web.dto.request.MovimientoLoteRequest;
import com.emersondev.infrastructure.web.dto.request.MovimientoRequest;
import com.emersondev.infrastructure.web.dto.response.MovimientoResponse;
import com.emersondev.infrastructure.web.util.PaginationUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/movimientos")
@RequiredArgsConstructor
public class MovimientoController {

  private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
          "createdAt", "movementNumber", "type", "quantity", "totalCost", "productName");

  private final RegistrarMovimientoUseCase registrarUseCase;
  private final ObtenerMovimientosUseCase obtenerUseCase;
  private final UsuarioRepository usuarioRepository;

  // POST /api/movimientos
  @PostMapping
  public ResponseEntity<MovimientoResponse> registrar(
          @Valid @RequestBody MovimientoRequest request,
          @AuthenticationPrincipal UserDetails userDetails) {

    MovimientoInventario movimiento = toDomain(request);
    String actor = resolveActorName(userDetails);
    if (actor != null) {
      movimiento.setCreatedBy(actor);
    }

    MovimientoInventario registrado = registrarUseCase.ejecutar(movimiento);

    return ResponseEntity.status(HttpStatus.CREATED)
            .body(toResponse(registrado));
  }

  // POST /api/movimientos/lote
  @PostMapping("/lote")
  public ResponseEntity<java.util.List<MovimientoResponse>> registrarLote(
          @Valid @RequestBody MovimientoLoteRequest request,
          @AuthenticationPrincipal UserDetails userDetails) {

    String actor = resolveActorName(userDetails);
    java.util.List<MovimientoInventario> lote = request.items().stream()
            .map(item -> {
              MovimientoInventario mov = toDomain(item);
              if (actor != null) {
                mov.setCreatedBy(actor);
              }
              return mov;
            })
            .toList();

    java.util.List<MovimientoResponse> respuestas = registrarUseCase.ejecutarLote(lote).stream()
            .map(this::toResponse)
            .toList();

    return ResponseEntity.status(HttpStatus.CREATED).body(respuestas);
  }

  // GET /api/movimientos
  @GetMapping
  public ResponseEntity<Page<MovimientoResponse>> obtenerTodos(
          @RequestParam(required = false) String type,
          @RequestParam(required = false) UUID productId,
          @RequestParam(required = false) String search,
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

    Pageable pageable = PaginationUtils.buildPageable(
            page, size, sortBy, sortDir, ALLOWED_SORT_FIELDS, "createdAt");

    Page<MovimientoInventario> movimientos = obtenerUseCase.obtenerPorFiltros(
            type, productId, search, desde, hasta, pageable);

    return ResponseEntity.ok(movimientos.map(this::toResponse));
  }

  private String resolveActorName(UserDetails userDetails) {
    if (userDetails == null) return null;
    Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
            .orElseThrow(() -> new UsuarioNotFoundException(userDetails.getUsername()));
    return (usuario.getNombre() != null && !usuario.getNombre().isBlank())
            ? usuario.getNombre()
            : usuario.getEmail();
  }

  private MovimientoInventario toDomain(MovimientoRequest request) {
    MovimientoInventario m = new MovimientoInventario();
    m.setType(request.type());
    m.setProductId(request.productId());
    m.setVarianteId(request.varianteId());
    m.setQuantity(request.quantity());
    m.setReason(request.reason());
    m.setSupplier(request.supplier());
    m.setInvoice(request.invoice());
    m.setUnitCost(request.unitCost());
    m.setNotes(request.notes());
    return m;
  }

  private MovimientoResponse toResponse(MovimientoInventario m) {
    return new MovimientoResponse(
            m.getId(),
            m.getMovementNumber(),
            m.getType(),
            m.getProductId(),
            m.getVarianteId(),
            m.getProductName(),
            m.getSize(),
            m.getColor(),
            m.getQuantity(),
            m.getQuantityBefore(),
            m.getQuantityAfter(),
            m.getReason(),
            m.getSupplier(),
            m.getInvoice(),
            m.getUnitCost(),
            m.getTotalCost(),
            m.getCreatedBy(),
            m.getNotes(),
            m.getCreatedAt()
    );
  }
}
