package com.emersondev.application.usecase.notificacion;

import com.emersondev.application.usecase.movimiento.MovimientoLoteRegistradoEvent;
import com.emersondev.application.usecase.movimiento.MovimientoRegistradoEvent;
import com.emersondev.application.usecase.venta.VentaCanceladaEvent;
import com.emersondev.application.usecase.venta.VentaRegistradaEvent;
import com.emersondev.domain.model.Configuracion;
import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.model.Notificacion;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ConfiguracionRepository;
import com.emersondev.domain.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificacionEventosListener {

  private static final int DEFAULT_LOW_STOCK_THRESHOLD = 5;

  private final GestionarNotificacionesUseCase notificacionesUseCase;
  private final ProductoRepository productoRepository;
  private final ConfiguracionRepository configuracionRepository;

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onVentaRegistrada(VentaRegistradaEvent event) {
    Venta venta = event.venta();
    if (venta == null) return;

    try {
      String numero = venta.getSaleNumber() != null ? venta.getSaleNumber() : "Venta";
      String total = formatSoles(venta.getTotal());
      String actor = (venta.getCreatedBy() != null && !venta.getCreatedBy().isBlank())
              ? " · " + venta.getCreatedBy()
              : "";

      notificacionesUseCase.emitir(Notificacion.builder()
              .type("success")
              .priority("info")
              .category("sales")
              .title("Venta registrada")
              .message(numero + " por S/ " + total + actor)
              .icon("point_of_sale")
              .actionLabel("Ver historial")
              .actionRoute("/sales")
              .targetRole("ADMIN")
              .dedupeKey("sale-created-" + numero)
              .build());

      evaluarCrucesDeStockTrasVenta(venta);
    } catch (Exception ex) {
      log.warn("Error emitiendo notificacion para venta {}: {}", venta.getSaleNumber(), ex.getMessage());
    }
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onVentaCancelada(VentaCanceladaEvent event) {
    Venta venta = event.venta();
    if (venta == null) return;

    try {
      String numero = venta.getSaleNumber() != null ? venta.getSaleNumber() : "Venta";
      String total = formatSoles(venta.getTotal());

      notificacionesUseCase.emitir(Notificacion.builder()
              .type("warning")
              .priority("important")
              .category("sales")
              .title("Venta anulada")
              .message(numero + " (S/ " + total + ") fue anulada y su stock fue restaurado")
              .icon("cancel")
              .actionLabel("Ver historial")
              .actionRoute("/sales")
              .targetRole("ADMIN")
              .dedupeKey("sale-cancelled-" + numero)
              .build());
    } catch (Exception ex) {
      log.warn("Error emitiendo notificacion para anulacion {}: {}", venta.getSaleNumber(), ex.getMessage());
    }
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onMovimientoRegistrado(MovimientoRegistradoEvent event) {
    MovimientoInventario mov = event.movimiento();
    if (mov == null) return;

    emitirNotificacionMovimientoConsolidado(
            java.util.List.of(mov),
            event.stockProductoAntes(),
            event.stockProductoDespues());
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  @Transactional(propagation = Propagation.REQUIRES_NEW)
  public void onMovimientoLoteRegistrado(MovimientoLoteRegistradoEvent event) {
    if (event == null || event.movimientos() == null || event.movimientos().isEmpty()) return;

    emitirNotificacionMovimientoConsolidado(
            event.movimientos(),
            event.stockProductoAntes(),
            event.stockProductoDespues());
  }

  private void emitirNotificacionMovimientoConsolidado(
          java.util.List<MovimientoInventario> movimientos,
          int stockProductoAntes,
          int stockProductoDespues) {

    MovimientoInventario primero = movimientos.getFirst();
    MovimientoInventario ultimo = movimientos.getLast();
    try {
      String numeroPrimero = primero.getMovementNumber() != null ? primero.getMovementNumber() : "MOV";
      String numeroUltimo = ultimo.getMovementNumber() != null ? ultimo.getMovementNumber() : numeroPrimero;
      String nombre = primero.getProductName() != null ? primero.getProductName() : "Prenda";

      if ("entrada".equalsIgnoreCase(primero.getType())) {
        int totalQty = movimientos.stream()
                .mapToInt(m -> m.getQuantity() != null ? m.getQuantity() : 0)
                .sum();
        String folioLabel = movimientos.size() > 1 && !numeroPrimero.equals(numeroUltimo)
                ? numeroPrimero + " al " + numeroUltimo
                : numeroPrimero;
        String detalleLineas = movimientos.size() > 1
                ? " (" + movimientos.size() + " variantes · stock actual: " + stockProductoDespues + ")"
                : " (stock actual: " + stockProductoDespues + ")";

        notificacionesUseCase.emitir(Notificacion.builder()
                .type("info")
                .priority("info")
                .category("stock")
                .title("Ingreso de mercadería")
                .message(folioLabel + " · +" + totalQty + " u. de " + nombre + detalleLineas)
                .icon("inventory_2")
                .actionLabel("Ver compras")
                .actionRoute("/inventario/compras")
                .targetRole("ADMIN")
                .dedupeKey("movement-" + numeroPrimero)
                .build());
      } else if ("ajuste".equalsIgnoreCase(primero.getType())) {
        emitirAlertaStockSiCruzoUmbral(
                primero.getProductId(),
                nombre,
                stockProductoAntes,
                stockProductoDespues);
      }
    } catch (Exception ex) {
      log.warn("Error emitiendo notificacion para movimiento {}: {}", primero.getMovementNumber(), ex.getMessage());
    }
  }

  private void evaluarCrucesDeStockTrasVenta(Venta venta) {
    if (venta.getItems() == null || venta.getItems().isEmpty()) return;

    Map<UUID, Integer> vendidosPorProducto = new LinkedHashMap<>();
    for (VentaItem item : venta.getItems()) {
      if (item.getProductId() != null && item.getQuantity() != null) {
        vendidosPorProducto.merge(item.getProductId(), item.getQuantity(), Integer::sum);
      }
    }

    for (Map.Entry<UUID, Integer> entry : vendidosPorProducto.entrySet()) {
      productoRepository.findById(entry.getKey()).ifPresent(producto -> {
        int stockDespues = producto.getStock() != null ? producto.getStock() : 0;
        int stockAntes = stockDespues + entry.getValue();
        emitirAlertaStockSiCruzoUmbral(producto.getId(), producto.getName(), stockAntes, stockDespues);
      });
    }
  }

  private void emitirAlertaStockSiCruzoUmbral(
          UUID productId,
          String productName,
          int stockAntes,
          int stockDespues) {

    Configuracion cfg = configuracionRepository.obtenerConfiguracionGlobal().orElse(null);
    boolean alertsEnabled = cfg == null || !Boolean.FALSE.equals(cfg.getLowStockAlerts());
    if (!alertsEnabled) return;

    int threshold = (cfg != null && cfg.getLowStockThreshold() != null && cfg.getLowStockThreshold() > 0)
            ? cfg.getLowStockThreshold()
            : DEFAULT_LOW_STOCK_THRESHOLD;

    if (stockDespues <= 0 && stockAntes > 0) {
      notificacionesUseCase.emitir(Notificacion.builder()
              .type("error")
              .priority("critical")
              .category("stock")
              .title("Prenda agotada")
              .message("\"" + productName + "\" se quedó sin stock (0 u.)")
              .icon("error")
              .actionLabel("Ver catálogo")
              .actionRoute("/inventario/productos")
              .targetRole("ALL")
              .dedupeKey("stock-out-" + productId)
              .build());
    } else if (stockDespues > 0 && stockDespues <= threshold && stockAntes > threshold) {
      notificacionesUseCase.emitir(Notificacion.builder()
              .type("warning")
              .priority("important")
              .category("stock")
              .title("Stock bajo")
              .message("\"" + productName + "\" bajó a " + stockDespues + " u. (mínimo: " + threshold + ")")
              .icon("warning")
              .actionLabel("Revisar stock")
              .actionRoute("/inventario/productos")
              .targetRole("ALL")
              .dedupeKey("stock-low-" + productId)
              .build());
    }
  }

  private String formatSoles(BigDecimal value) {
    BigDecimal safe = value != null ? value : BigDecimal.ZERO;
    DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.US);
    DecimalFormat df = new DecimalFormat("#,##0.00", symbols);
    return df.format(safe);
  }
}
