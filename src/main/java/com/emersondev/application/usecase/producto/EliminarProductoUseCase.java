package com.emersondev.application.usecase.producto;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EliminarProductoUseCase {

  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;
  private final VentaRepository ventaRepository;

  @Transactional
  public void ejecutar(UUID id) {
    log.info("Eliminando producto con id: {}", id);

    if (!productoRepository.existsById(id)) {
      throw new ProductoNotFoundException(id.toString());
    }

    if (ventaRepository.existsByProductId(id)) {
      throw new IllegalStateException(
              "No se puede eliminar un producto con ventas registradas; marcalo como inactive");
    }

    varianteRepository.deleteByProductId(id);
    productoRepository.deleteById(id);
    log.info("Producto y variantes eliminados exitosamente: {}", id);
  }
}
