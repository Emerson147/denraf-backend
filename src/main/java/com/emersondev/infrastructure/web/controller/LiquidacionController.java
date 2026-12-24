package com.emersondev.infrastructure.web.controller;

import com.emersondev.application.usecase.liquidacion.ObtenerLiquidacionUseCase;
import com.emersondev.domain.model.EstadoLiquidacion;
import com.emersondev.infrastructure.web.dto.response.LiquidacionItemResponse;
import com.emersondev.infrastructure.web.dto.response.LiquidacionResponse;
import com.emersondev.infrastructure.web.dto.response.LiquidacionResumenResponse;
import com.emersondev.infrastructure.web.mapper.LiquidacionDtoMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/liquidacion")
@RequiredArgsConstructor
public class LiquidacionController {

  private final ObtenerLiquidacionUseCase obtenerLiquidacionUseCase;
  private final LiquidacionDtoMapper mapper;

  // GET /api/liquidacion
  @GetMapping
  public ResponseEntity<LiquidacionResponse> obtenerLiquidacion() {
    ObtenerLiquidacionUseCase.LiquidacionCompleta resultado =
            obtenerLiquidacionUseCase.obtenerCompleta();

    List<LiquidacionItemResponse> items = resultado.items().stream()
            .map(mapper::toItemResponse)
            .toList();

    LiquidacionResumenResponse resumenResponse =
            mapper.toResumenResponse(resultado.resumen());

    return ResponseEntity.ok(new LiquidacionResponse(resumenResponse, items));
  }

  // GET /api/liquidacion/congelados
  @GetMapping("/congelados")
  public ResponseEntity<List<LiquidacionItemResponse>> obtenerCongelados() {
    List<LiquidacionItemResponse> congelados = obtenerLiquidacionUseCase
            .obtenerPorEstado(EstadoLiquidacion.CONGELADO).stream()
            .map(mapper::toItemResponse)
            .toList();

    return ResponseEntity.ok(congelados);
  }

  // GET /api/liquidacion/lentos
  @GetMapping("/lentos")
  public ResponseEntity<List<LiquidacionItemResponse>> obtenerLentos() {
    List<LiquidacionItemResponse> lentos = obtenerLiquidacionUseCase
            .obtenerPorEstado(EstadoLiquidacion.LENTO).stream()
            .map(mapper::toItemResponse)
            .toList();

    return ResponseEntity.ok(lentos);
  }

  // GET /api/liquidacion/resumen
  @GetMapping("/resumen")
  public ResponseEntity<LiquidacionResumenResponse> obtenerResumen() {
    return ResponseEntity.ok(
            mapper.toResumenResponse(obtenerLiquidacionUseCase.obtenerResumen()));
  }
}
