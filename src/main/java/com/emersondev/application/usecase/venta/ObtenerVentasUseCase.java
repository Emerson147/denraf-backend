package com.emersondev.application.usecase.venta;

import com.emersondev.domain.exception.VentaNotFoundException;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerVentasUseCase {

  private final VentaRepository ventaRepository;

  public Page<Venta> obtenerTodos(
          String status,
          LocalDateTime desde,
          LocalDateTime hasta,
          Pageable pageable) {

    String statusLimpio = (status != null && !status.isBlank()) ? status.trim() : null;
    if (statusLimpio == null && desde == null && hasta == null) {
      return ventaRepository.findAllPaginado(pageable);
    }
    return ventaRepository.findByFiltros(statusLimpio, desde, hasta, pageable);
  }

  public Venta obtenerPorId(UUID id) {
    log.debug("Obteniendo venta con id: {}", id);
    return ventaRepository.findById(id)
            .orElseThrow(() -> new VentaNotFoundException(id.toString()));
  }

  public Venta obtenerPorNumero(String saleNumber) {
    log.debug("Obteniendo venta con numero: {}", saleNumber);
    return ventaRepository.findBySaleNumber(saleNumber)
            .orElseThrow(() -> new VentaNotFoundException(saleNumber));
  }

  public List<Venta> obtenerPorFecha(LocalDateTime desde, LocalDateTime hasta) {
    return ventaRepository.findByFecha(desde, hasta);
  }

  public List<Venta> obtenerPorStatus(String status) {
    return ventaRepository.findByStatus(status);
  }
}
