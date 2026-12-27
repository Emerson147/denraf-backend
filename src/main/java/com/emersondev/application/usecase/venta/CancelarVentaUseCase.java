package com.emersondev.application.usecase.venta;

import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.VarianteNotFoundException;
import com.emersondev.domain.exception.VentaNotFoundException;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class CancelarVentaUseCase {

  private final VentaRepository ventaRepository;
  private final ProductoRepository productoRepository;
  private final VarianteRepository varianteRepository;
  private final ClienteRepository clienteRepository;
  private final ApplicationEventPublisher eventPublisher;

  @Transactional
  public Venta ejecutar(UUID id) {
    return ejecutar(id, null, true);
  }

  @Transactional
  public Venta ejecutar(UUID id, String reason, boolean restoreStock) {
    log.info("Cancelando venta con id: {} (restoreStock={})", id, restoreStock);

    Venta venta = ventaRepository.findById(id)
            .orElseThrow(() -> new VentaNotFoundException(id.toString()));

    if (!venta.sePuedeCancelar()) {
      throw new IllegalStateException(
              "La venta " + venta.getSaleNumber() + " no se puede cancelar en estado: " + venta.getStatus());
    }

    if (restoreStock && venta.getItems() != null) {
      for (VentaItem item : venta.getItems()) {
        Producto producto = productoRepository.findById(item.getProductId())
                .orElseThrow(() -> new ProductoNotFoundException(item.getProductId().toString()));

        producto.restaurarStock(item.getQuantity());
        productoRepository.save(producto);

        if (item.getVarianteId() != null) {
          Variante variante = varianteRepository.findById(item.getVarianteId())
                  .orElseThrow(() -> new VarianteNotFoundException(item.getVarianteId().toString()));
          variante.restaurarStock(item.getQuantity());
          varianteRepository.save(variante);
          log.info("Stock variante devuelto - {}/{} | +{}",
                  variante.getSize(), variante.getColor(), item.getQuantity());
        }

        log.info("Stock producto devuelto - {} | +{}", producto.getName(), item.getQuantity());
      }
    }

    if (venta.getCustomerId() != null) {
      clienteRepository.findById(venta.getCustomerId()).ifPresent(cliente -> {
        cliente.revertirCompra(venta.getTotal());
        clienteRepository.save(cliente);
        log.info("LTV revertido para cliente {}", cliente.getId());
      });
    }

    if (reason != null && !reason.isBlank()) {
      String cleanReason = reason.trim();
      String cancelNote = "Anulación: " + cleanReason;
      String existing = venta.getNotes();
      venta.setNotes(existing != null && !existing.isBlank()
              ? existing.trim() + " · " + cancelNote
              : cancelNote);
    }

    venta.setStatus("cancelled");
    Venta cancelada = ventaRepository.save(venta);
    log.info("Venta {} cancelada exitosamente", venta.getSaleNumber());

    if (eventPublisher != null) {
      eventPublisher.publishEvent(new VentaCanceladaEvent(cancelada));
    }

    return cancelada;
  }
}
