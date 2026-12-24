package com.emersondev.application.usecase.venta;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.StockInsuficienteException;
import com.emersondev.domain.exception.VarianteNotFoundException;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.ConfiguracionRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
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
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrarVentaUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");
  private static final BigDecimal IGV_DEFECTO = new BigDecimal("18");

  private final VentaRepository ventaRepository;
  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;
  private final ClienteRepository clienteRepository;
  private final ConfiguracionRepository configuracionRepository;
  private final ApplicationEventPublisher eventPublisher;

  @Transactional
  public Venta ejecutar(Venta venta) {
    if (venta == null || venta.getItems() == null || venta.getItems().isEmpty()) {
      throw new IllegalArgumentException("La venta debe contener al menos un item");
    }

    log.info("Registrando nueva venta con {} items", venta.getItems().size());

    Map<UUID, Producto> productosCargados = new LinkedHashMap<>();
    Map<UUID, Variante> variantesCargadas = new LinkedHashMap<>();
    Map<UUID, Integer> cantidadPorProducto = new LinkedHashMap<>();
    Map<UUID, Integer> cantidadPorVariante = new LinkedHashMap<>();

    // PASO 1 — Validar items, propiedad producto-variante y agregar cantidades totales
    List<VentaItem> itemsProcesados = prepararYValidarItems(
            venta.getItems(),
            productosCargados,
            variantesCargadas,
            cantidadPorProducto,
            cantidadPorVariante);

    // PASO 2 — Verificar stock agregado (evita sobreventa con lineas duplicadas)
    validarStockAgregado(productosCargados, variantesCargadas, cantidadPorProducto, cantidadPorVariante);

    venta.setItems(itemsProcesados);

    // PASO 3 — Calcular subtotal, total e IGV usando configuracion vigente
    venta.calcularSubtotal();
    venta.calcularTotal(obtenerPorcentajeIgv());

    // PASO 4 — Generar numero de venta atomico mediante secuencia
    String saleNumber = generarNumeroVenta();
    venta.setSaleNumber(saleNumber);
    venta.setStatus("completed");
    venta.setCreatedAt(LocalDateTime.now(ZONA_PERU));

    // PASO 5 — Descontar stock reutilizando entidades ya cargadas
    descontarStock(productosCargados, variantesCargadas, cantidadPorProducto, cantidadPorVariante);

    // PASO 6 — Guardar venta
    Venta ventaGuardada = ventaRepository.save(venta);
    log.info("Venta registrada exitosamente: {}", saleNumber);

    // PASO 7 — Actualizar LTV del cliente dentro de la transaccion
    if (venta.getCustomerId() != null) {
      clienteRepository.findById(venta.getCustomerId()).ifPresent(cliente -> {
        cliente.registrarCompra(ventaGuardada.getTotal());
        clienteRepository.save(cliente);
        log.info("LTV actualizado para el cliente {}", cliente.getId());
      });
    }

    // PASO 8 — Publicar evento post-commit para gamificacion (aislado de esta transaccion)
    if (venta.getVendedorId() != null) {
      eventPublisher.publishEvent(new VentaRegistradaEvent(venta.getVendedorId(), ventaGuardada));
    }

    return ventaGuardada;
  }

  private List<VentaItem> prepararYValidarItems(
          List<VentaItem> items,
          Map<UUID, Producto> productosCargados,
          Map<UUID, Variante> variantesCargadas,
          Map<UUID, Integer> cantidadPorProducto,
          Map<UUID, Integer> cantidadPorVariante) {

    List<VentaItem> procesados = new ArrayList<>(items.size());

    for (VentaItem item : items) {
      if (item == null || item.getProductId() == null) {
        throw new IllegalArgumentException("Cada item debe especificar productId");
      }
      if (item.getQuantity() == null || item.getQuantity() <= 0) {
        throw new IllegalArgumentException("La cantidad de cada item debe ser mayor a 0");
      }

      Producto producto = productosCargados.computeIfAbsent(
              item.getProductId(),
              id -> productoRepository.findById(id)
                      .orElseThrow(() -> new ProductoNotFoundException(id.toString())));

      if (!producto.estaActivo()) {
        throw new IllegalStateException("El producto no esta activo para la venta: " + producto.getName());
      }

      if (item.getVarianteId() != null) {
        Variante variante = variantesCargadas.computeIfAbsent(
                item.getVarianteId(),
                id -> varianteRepository.findById(id)
                        .orElseThrow(() -> new VarianteNotFoundException(id.toString())));

        if (!producto.getId().equals(variante.getProductId())) {
          throw new IllegalArgumentException(
                  "La variante " + variante.getId() + " no pertenece al producto " + producto.getId());
        }

        item.setSize(variante.getSize());
        item.setColor(variante.getColor());
        cantidadPorVariante.merge(variante.getId(), item.getQuantity(), Integer::sum);
      }

      cantidadPorProducto.merge(producto.getId(), item.getQuantity(), Integer::sum);

      item.setProductName(producto.getName());
      item.setUnitPrice(producto.getPrice());
      item.setUnitCost(producto.getCost() != null ? producto.getCost() : BigDecimal.ZERO);
      item.calcularSubtotal();
      procesados.add(item);
    }

    return procesados;
  }

  private void validarStockAgregado(
          Map<UUID, Producto> productosCargados,
          Map<UUID, Variante> variantesCargadas,
          Map<UUID, Integer> cantidadPorProducto,
          Map<UUID, Integer> cantidadPorVariante) {

    for (Map.Entry<UUID, Integer> entry : cantidadPorVariante.entrySet()) {
      Variante variante = variantesCargadas.get(entry.getKey());
      int stockDisponible = variante.getStock() != null ? variante.getStock() : 0;
      if (stockDisponible < entry.getValue()) {
        Producto producto = productosCargados.get(variante.getProductId());
        String nombreProducto = producto != null ? producto.getName() : variante.getProductId().toString();
        throw new StockInsuficienteException(
                nombreProducto + " talla " + variante.getSize() + " color " + variante.getColor());
      }
    }

    for (Map.Entry<UUID, Integer> entry : cantidadPorProducto.entrySet()) {
      Producto producto = productosCargados.get(entry.getKey());
      int stockDisponible = producto.getStock() != null ? producto.getStock() : 0;
      if (stockDisponible < entry.getValue()) {
        throw new StockInsuficienteException(producto.getName());
      }
    }
  }

  private void descontarStock(
          Map<UUID, Producto> productosCargados,
          Map<UUID, Variante> variantesCargadas,
          Map<UUID, Integer> cantidadPorProducto,
          Map<UUID, Integer> cantidadPorVariante) {

    for (Map.Entry<UUID, Integer> entry : cantidadPorVariante.entrySet()) {
      Variante variante = variantesCargadas.get(entry.getKey());
      int stockAnterior = variante.getStock();
      variante.descontarStock(entry.getValue());
      varianteRepository.save(variante);
      log.info("Stock variante actualizado - {}/{} | Antes: {} | Despues: {}",
              variante.getSize(), variante.getColor(), stockAnterior, variante.getStock());
    }

    for (Map.Entry<UUID, Integer> entry : cantidadPorProducto.entrySet()) {
      Producto producto = productosCargados.get(entry.getKey());
      int stockAnterior = producto.getStock();
      producto.descontarStock(entry.getValue());
      productoRepository.save(producto);
      log.info("Stock producto actualizado - {} | Antes: {} | Despues: {}",
              producto.getName(), stockAnterior, producto.getStock());
    }
  }

  private BigDecimal obtenerPorcentajeIgv() {
    return configuracionRepository.obtenerConfiguracionGlobal()
            .map(Configuracion::getTaxPercent)
            .map(BigDecimal::valueOf)
            .orElse(IGV_DEFECTO);
  }

  private String generarNumeroVenta() {
    Long secuencia = ventaRepository.nextSaleSequence();
    return String.format("VENTA-%04d", secuencia);
  }
}
