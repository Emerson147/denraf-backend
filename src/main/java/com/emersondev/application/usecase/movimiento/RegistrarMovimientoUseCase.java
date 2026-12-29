package com.emersondev.application.usecase.movimiento;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.VarianteNotFoundException;
import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.MovimientoRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrarMovimientoUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final MovimientoRepository movimientoRepository;
  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;
  private final ApplicationEventPublisher eventPublisher;

  private record ResultadoLinea(
          MovimientoInventario movimiento,
          int stockProductoAntes,
          int stockProductoDespues
  ) {
  }

  @Transactional
  public MovimientoInventario ejecutar(MovimientoInventario movimiento) {
    ResultadoLinea resultado = procesarLinea(movimiento);

    if (eventPublisher != null) {
      eventPublisher.publishEvent(new MovimientoRegistradoEvent(
              resultado.movimiento(),
              resultado.stockProductoAntes(),
              resultado.stockProductoDespues()));
    }

    return resultado.movimiento();
  }

  @Transactional
  public List<MovimientoInventario> ejecutarLote(List<MovimientoInventario> movimientos) {
    if (movimientos == null || movimientos.isEmpty()) {
      throw new IllegalArgumentException("El lote de movimientos no puede estar vacio");
    }
    if (movimientos.size() > 100) {
      throw new IllegalArgumentException("El lote no puede superar 100 movimientos por operacion");
    }

    List<MovimientoInventario> guardados = new ArrayList<>(movimientos.size());
    Map<UUID, List<MovimientoInventario>> porProducto = new LinkedHashMap<>();
    Map<UUID, Integer> stockAntesPorProducto = new LinkedHashMap<>();
    Map<UUID, Integer> stockDespuesPorProducto = new LinkedHashMap<>();

    for (MovimientoInventario item : movimientos) {
      ResultadoLinea res = procesarLinea(item);
      MovimientoInventario guardado = res.movimiento();
      guardados.add(guardado);

      UUID prodId = guardado.getProductId();
      porProducto.computeIfAbsent(prodId, k -> new ArrayList<>()).add(guardado);
      stockAntesPorProducto.putIfAbsent(prodId, res.stockProductoAntes());
      stockDespuesPorProducto.put(prodId, res.stockProductoDespues());
    }

    if (eventPublisher != null) {
      for (Map.Entry<UUID, List<MovimientoInventario>> entry : porProducto.entrySet()) {
        UUID prodId = entry.getKey();
        eventPublisher.publishEvent(new MovimientoLoteRegistradoEvent(
                List.copyOf(entry.getValue()),
                stockAntesPorProducto.getOrDefault(prodId, 0),
                stockDespuesPorProducto.getOrDefault(prodId, 0)));
      }
    }

    return guardados;
  }

  private ResultadoLinea procesarLinea(MovimientoInventario movimiento) {
    if (movimiento == null || movimiento.getProductId() == null) {
      throw new IllegalArgumentException("El movimiento debe especificar productId");
    }
    if (movimiento.getType() == null || movimiento.getType().isBlank()) {
      throw new IllegalArgumentException("El tipo de movimiento es obligatorio");
    }
    if (movimiento.getQuantity() == null) {
      throw new IllegalArgumentException("La cantidad del movimiento es obligatoria");
    }

    String tipo = movimiento.getType().trim().toLowerCase(Locale.ROOT);
    validarTipoYCantidad(tipo, movimiento.getQuantity());
    movimiento.setType(tipo);

    log.info("Registrando movimiento tipo: {} para producto: {}", tipo, movimiento.getProductId());

    Producto producto = productoRepository.findById(movimiento.getProductId())
            .orElseThrow(() -> new ProductoNotFoundException(movimiento.getProductId().toString()));

    movimiento.setProductName(producto.getName());
    int stockProductoAntes = producto.getStock() != null ? producto.getStock() : 0;

    if (movimiento.getVarianteId() != null) {
      Variante variante = varianteRepository.findById(movimiento.getVarianteId())
              .orElseThrow(() -> new VarianteNotFoundException(movimiento.getVarianteId().toString()));

      if (!producto.getId().equals(variante.getProductId())) {
        throw new IllegalArgumentException(
                "La variante " + variante.getId() + " no pertenece al producto " + producto.getId());
      }

      movimiento.setSize(variante.getSize());
      movimiento.setColor(variante.getColor());

      int stockAntes = variante.getStock() != null ? variante.getStock() : 0;
      int stockDespues = calcularStockDespues(tipo, stockAntes, movimiento.getQuantity());
      int delta = stockDespues - stockAntes;

      movimiento.setQuantityBefore(stockAntes);
      movimiento.setQuantityAfter(stockDespues);

      variante.setStock(stockDespues);
      varianteRepository.save(variante);

      int stockProductoActual = producto.getStock() != null ? producto.getStock() : 0;
      producto.setStock(Math.max(0, stockProductoActual + delta));

      log.info("Stock variante {}-{}: {} -> {} (stock producto: {} -> {})",
              variante.getSize(), variante.getColor(), stockAntes, stockDespues,
              stockProductoActual, producto.getStock());
    } else {
      if (!varianteRepository.findByProductId(producto.getId()).isEmpty()) {
        throw new IllegalArgumentException(
                "El producto '" + producto.getName() + "' gestiona stock por variantes; debes especificar varianteId");
      }

      int stockAntes = producto.getStock() != null ? producto.getStock() : 0;
      int stockDespues = calcularStockDespues(tipo, stockAntes, movimiento.getQuantity());

      movimiento.setQuantityBefore(stockAntes);
      movimiento.setQuantityAfter(stockDespues);

      producto.setStock(stockDespues);

      log.info("Stock producto {}: {} -> {}", producto.getName(), stockAntes, stockDespues);
    }

    if ("entrada".equals(tipo)
            && movimiento.getUnitCost() != null
            && movimiento.getUnitCost().compareTo(BigDecimal.ZERO) > 0) {
      producto.setCost(movimiento.getUnitCost());
    }
    producto.setUpdatedAt(LocalDateTime.now(ZONA_PERU));
    productoRepository.save(producto);

    movimiento.calcularTotalCost();
    movimiento.setMovementNumber(generarNumero(tipo));
    movimiento.setCreatedAt(LocalDateTime.now(ZONA_PERU));

    MovimientoInventario guardado = movimientoRepository.save(movimiento);
    log.info("Movimiento registrado: {}", guardado.getMovementNumber());

    int stockProductoDespues = producto.getStock() != null ? producto.getStock() : 0;
    return new ResultadoLinea(guardado, stockProductoAntes, stockProductoDespues);
  }

  private void validarTipoYCantidad(String tipo, int cantidad) {
    switch (tipo) {
      case "entrada" -> {
        if (cantidad <= 0) {
          throw new IllegalArgumentException("La cantidad en una entrada debe ser mayor a 0");
        }
      }
      case "ajuste" -> {
        if (cantidad < 0) {
          throw new IllegalArgumentException("El stock objetivo en un ajuste no puede ser negativo");
        }
      }
      default -> throw new IllegalArgumentException(
              "Tipo de movimiento no valido: '" + tipo + "'. Valores permitidos: entrada, ajuste");
    }
  }

  private int calcularStockDespues(String type, int stockActual, int cantidad) {
    return switch (type) {
      case "entrada" -> stockActual + cantidad;
      case "ajuste" -> cantidad;
      default -> throw new IllegalArgumentException("Tipo de movimiento no valido: " + type);
    };
  }

  private String generarNumero(String type) {
    String prefijo = "entrada".equals(type) ? "ENTR" : "AJUS";
    Long secuencia = movimientoRepository.nextMovementSequence(type);
    return String.format("%s-%04d", prefijo, secuencia);
  }
}
