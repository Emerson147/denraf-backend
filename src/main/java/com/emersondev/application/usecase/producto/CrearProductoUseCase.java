package com.emersondev.application.usecase.producto;

import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrearProductoUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;

  @Transactional
  public Producto ejecutar(Producto producto, List<Variante> variantes) {
    log.info("Creando nuevo producto: {}", producto.getName());

    if (producto.getStatus() == null || producto.getStatus().isBlank()) {
      producto.setStatus("active");
    }
    if (producto.getMinStock() == null) {
      producto.setMinStock(5);
    }
    if (producto.getCost() == null) {
      producto.setCost(BigDecimal.ZERO);
    }

    if (variantes != null && !variantes.isEmpty()) {
      int stockTotal = variantes.stream()
              .mapToInt(v -> v.getStock() != null ? v.getStock() : 0)
              .sum();
      producto.setStock(stockTotal);
      log.info("Stock total calculado desde variantes: {}", stockTotal);
    } else if (producto.getStock() == null) {
      producto.setStock(0);
    }

    LocalDateTime ahora = LocalDateTime.now(ZONA_PERU);
    producto.setVersion(null);
    producto.setCreatedAt(ahora);
    producto.setUpdatedAt(ahora);

    Producto creado = productoRepository.save(producto);
    log.info("Producto creado con id: {}", creado.getId());

    List<Variante> guardadas = new ArrayList<>();
    if (variantes != null && !variantes.isEmpty()) {
      for (Variante variante : variantes) {
        variante.setId(null);
        variante.setVersion(null);
        variante.setProductId(creado.getId());
        if (variante.getStock() == null) {
          variante.setStock(0);
        }
        guardadas.add(varianteRepository.save(variante));
      }
    }

    creado.setVariantes(guardadas);
    return creado;
  }
}
