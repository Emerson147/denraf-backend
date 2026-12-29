package com.emersondev.application.usecase.producto;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EliminarProductoUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;
  private final VentaRepository ventaRepository;

  @Transactional
  public void ejecutar(UUID id) {
    log.info("Eliminando/archivando producto con id: {}", id);

    Producto producto = productoRepository.findById(id)
            .orElseThrow(() -> new ProductoNotFoundException(id.toString()));

    if (ventaRepository.existsByProductId(id)) {
      producto.setStatus("inactive");
      producto.setUpdatedAt(LocalDateTime.now(ZONA_PERU));
      productoRepository.save(producto);
      log.info("Producto con ventas registradas archivado (inactive): {}", id);
      return;
    }

    varianteRepository.deleteByProductId(id);
    productoRepository.deleteById(id);
    log.info("Producto y variantes eliminados exitosamente: {}", id);
  }
}
