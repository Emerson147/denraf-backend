package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.venta.CancelarVentaUseCase;
import com.emersondev.application.usecase.venta.ObtenerVentasUseCase;
import com.emersondev.application.usecase.venta.RegistrarVentaUseCase;
import com.emersondev.domain.model.Venta;
import com.emersondev.infrastructure.web.dto.request.VentaRequest;
import com.emersondev.infrastructure.web.dto.response.VentaResponse;
import com.emersondev.infrastructure.web.mapper.VentaDtoMapper;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/ventas")
@RequiredArgsConstructor
public class VentaController {

  private final RegistrarVentaUseCase registrarVentaUseCase;
  private final ObtenerVentasUseCase obtenerVentasUseCase;
  private final CancelarVentaUseCase cancelarVentaUseCase;
  private final VentaDtoMapper mapper;

  // POST /api/ventas
  @PostMapping
  public ResponseEntity<VentaResponse> registrar(
          @Valid @RequestBody VentaRequest request) {

    Venta venta = mapper.toDomain(request);
    Venta registrada = registrarVentaUseCase.ejecutar(venta);
    return ResponseEntity.status(HttpStatus.CREATED)
            .body(mapper.toResponse(registrada));
  }

  // GET /api/ventas
  @GetMapping
  public ResponseEntity<List<VentaResponse>> obtenerTodas(
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime desde,
          @RequestParam(required = false)
          @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
          LocalDateTime hasta,
          @RequestParam(required = false) String status) {

    List<Venta> ventas;

    if (desde != null && hasta != null) {
      ventas = obtenerVentasUseCase.obtenerPorFecha(desde, hasta);
    } else if (status != null) {
      ventas = obtenerVentasUseCase.obtenerPorStatus(status);
    } else {
      ventas = obtenerVentasUseCase.obtenerTodas();
    }

    List<VentaResponse> response = ventas.stream()
            .map(mapper::toResponse)
            .toList();

    return ResponseEntity.ok(response);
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
  public ResponseEntity<VentaResponse> cancelar(@PathVariable UUID id) {
    Venta cancelada = cancelarVentaUseCase.ejecutar(id);
    return ResponseEntity.ok(mapper.toResponse(cancelada));
  }
}
