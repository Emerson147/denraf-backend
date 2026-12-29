package com.emersondev.application.usecase.producto;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ActualizarProductoUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;

  @Transactional
  public Producto ejecutar(UUID id, Producto productoActualizado, List<Variante> variantesActualizadas) {
    log.info("Actualizando producto con id: {}", id);

    Producto productoExistente = productoRepository.findById(id)
            .orElseThrow(() -> new ProductoNotFoundException(id.toString()));

    if (productoActualizado.getName() != null) {
      productoExistente.setName(productoActualizado.getName());
    }
    if (productoActualizado.getCategoria() != null) {
      productoExistente.setCategoria(productoActualizado.getCategoria());
    }
    if (productoActualizado.getBrand() != null) {
      productoExistente.setBrand(productoActualizado.getBrand());
    }
    if (productoActualizado.getPrice() != null) {
      productoExistente.setPrice(productoActualizado.getPrice());
    }
    if (productoActualizado.getCost() != null) {
      productoExistente.setCost(productoActualizado.getCost());
    }
    if (productoActualizado.getMinStock() != null) {
      productoExistente.setMinStock(productoActualizado.getMinStock());
    }
    if (productoActualizado.getSizes() != null) {
      productoExistente.setSizes(productoActualizado.getSizes());
    }
    if (productoActualizado.getColors() != null) {
      productoExistente.setColors(productoActualizado.getColors());
    }
    if (productoActualizado.getImage() != null) {
      productoExistente.setImage(productoActualizado.getImage());
    }
    if (productoActualizado.getBarcode() != null) {
      productoExistente.setBarcode(productoActualizado.getBarcode());
    }
    if (productoActualizado.getStatus() != null) {
      productoExistente.setStatus(productoActualizado.getStatus());
    }

    List<Variante> variantesActuales = varianteRepository.findByProductId(id);
    List<Variante> variantesFinales;

    if (variantesActualizadas != null) {
      variantesFinales = sincronizarVariantes(id, variantesActuales, variantesActualizadas);
      if (!variantesFinales.isEmpty()) {
        int stockTotal = variantesFinales.stream()
                .mapToInt(v -> v.getStock() != null ? v.getStock() : 0)
                .sum();
        productoExistente.setStock(stockTotal);
        log.info("Stock total actualizado desde variantes: {}", stockTotal);
      } else if (productoActualizado.getStock() != null) {
        productoExistente.setStock(productoActualizado.getStock());
      }
    } else {
      variantesFinales = variantesActuales;
      if (!variantesActuales.isEmpty()) {
        int stockTotal = variantesActuales.stream()
                .mapToInt(v -> v.getStock() != null ? v.getStock() : 0)
                .sum();
        productoExistente.setStock(stockTotal);
      } else if (productoActualizado.getStock() != null) {
        productoExistente.setStock(productoActualizado.getStock());
      }
    }

    productoExistente.setUpdatedAt(LocalDateTime.now(ZONA_PERU));

    Producto actualizado = productoRepository.save(productoExistente);
    actualizado.setVariantes(variantesFinales);
    log.info("Producto actualizado exitosamente: {}", actualizado.getName());

    return actualizado;
  }

  @Transactional
  public Producto reactivar(UUID id) {
    log.info("Reactivando producto con id: {}", id);

    Producto productoExistente = productoRepository.findById(id)
            .orElseThrow(() -> new ProductoNotFoundException(id.toString()));

    productoExistente.setStatus("active");
    productoExistente.setUpdatedAt(LocalDateTime.now(ZONA_PERU));

    Producto actualizado = productoRepository.save(productoExistente);
    actualizado.setVariantes(varianteRepository.findByProductId(id));
    log.info("Producto reactivado exitosamente: {}", actualizado.getName());

    return actualizado;
  }

  private List<Variante> sincronizarVariantes(
          UUID productId,
          List<Variante> existentes,
          List<Variante> entrantes) {

    Map<UUID, Variante> existentesPorId = existentes.stream()
            .filter(v -> v.getId() != null)
            .collect(Collectors.toMap(Variante::getId, Function.identity(), (a, b) -> a));

    Set<UUID> idsConservados = new HashSet<>();
    List<Variante> resultado = new ArrayList<>(entrantes.size());

    for (Variante incoming : entrantes) {
      if (incoming.getStock() != null && incoming.getStock() < 0) {
        throw new IllegalArgumentException("El stock de la variante no puede ser negativo");
      }

      if (incoming.getId() != null) {
        Variante existente = existentesPorId.get(incoming.getId());
        if (existente == null) {
          throw new IllegalArgumentException(
                  "La variante " + incoming.getId() + " no pertenece al producto " + productId);
        }
        // Preserva ID y @Version existente al actualizar
        existente.setSize(incoming.getSize());
        existente.setColor(incoming.getColor());
        existente.setStock(incoming.getStock() != null ? incoming.getStock() : 0);
        existente.setBarcode(incoming.getBarcode());
        resultado.add(varianteRepository.save(existente));
        idsConservados.add(existente.getId());
      } else {
        incoming.setProductId(productId);
        incoming.setVersion(null);
        if (incoming.getStock() == null) {
          incoming.setStock(0);
        }
        resultado.add(varianteRepository.save(incoming));
      }
    }

    for (Variante actual : existentes) {
      if (actual.getId() != null && !idsConservados.contains(actual.getId())) {
        varianteRepository.deleteById(actual.getId());
        log.info("Variante eliminada: {}", actual.getId());
      }
    }

    return resultado;
  }
}
