package com.emersondev.application.usecase.producto;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActualizarProductoUseCase {

  private final ProductoRepository productoRepository;

  public Producto ejecutar(UUID id, Producto productoActualizado) {
    log.info("Actualizando producto con id: {}", id);

    Producto productoExistente = productoRepository.findById(id)
            .orElseThrow(() -> {
              log.error("Producto no encontrado con id: {}", id);
              return new ProductoNotFoundException(id.toString());
            });

    productoExistente.setName(productoActualizado.getName());
    productoExistente.setCategoria(productoActualizado.getCategoria());
    productoExistente.setBrand(productoActualizado.getBrand());
    productoExistente.setPrice(productoActualizado.getPrice());
    productoExistente.setCost(productoActualizado.getCost());
    productoExistente.setStock(productoActualizado.getStock());
    productoExistente.setMinStock(productoActualizado.getMinStock());
    productoExistente.setSizes(productoActualizado.getSizes());
    productoExistente.setColors(productoActualizado.getColors());
    productoExistente.setImage(productoActualizado.getImage());
    productoExistente.setBarcode(productoActualizado.getBarcode());
    productoExistente.setStatus(productoActualizado.getStatus());
    productoExistente.setUpdatedAt(LocalDateTime.now());

    Producto actualizado = productoRepository.save(productoExistente);
    log.info("Producto actualizado exitosamente: {}", actualizado.getName());

    return actualizado;
  }
}