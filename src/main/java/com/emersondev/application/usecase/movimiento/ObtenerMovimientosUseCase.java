package com.emersondev.application.usecase.movimiento;

import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.repository.MovimientoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerMovimientosUseCase {

  private final MovimientoRepository movimientoRepository;

  public List<MovimientoInventario> obtenerTodos() {
    return movimientoRepository.findAll();
  }

  public Page<MovimientoInventario> obtenerTodosPaginado(Pageable pageable) {
    return movimientoRepository.findAllPaginado(pageable);
  }

  public Page<MovimientoInventario> obtenerPorFiltros(
          String type,
          UUID productId,
          LocalDateTime desde,
          LocalDateTime hasta,
          Pageable pageable) {

    String tipoLimpio = (type != null && !type.isBlank()) ? type.trim() : null;
    if (tipoLimpio == null && productId == null && desde == null && hasta == null) {
      return movimientoRepository.findAllPaginado(pageable);
    }
    return movimientoRepository.findByFiltros(tipoLimpio, productId, desde, hasta, pageable);
  }

  public List<MovimientoInventario> obtenerPorProducto(UUID productId) {
    return movimientoRepository.findByProductId(productId);
  }

  public List<MovimientoInventario> obtenerPorTipo(String type) {
    return movimientoRepository.findByType(type);
  }

  public Page<MovimientoInventario> obtenerPorTipoPaginado(String type, Pageable pageable) {
    return movimientoRepository.findByTypePaginado(type, pageable);
  }

  public List<MovimientoInventario> obtenerPorFecha(LocalDateTime desde, LocalDateTime hasta) {
    return movimientoRepository.findByFecha(desde, hasta);
  }
}
