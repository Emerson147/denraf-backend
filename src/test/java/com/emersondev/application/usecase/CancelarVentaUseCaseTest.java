package com.emersondev.application.usecase;

import com.emersondev.application.usecase.venta.CancelarVentaUseCase;
import com.emersondev.domain.exception.VentaNotFoundException;
import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("CancelarVentaUseCase — Restauracion de stock de variantes y LTV")
class CancelarVentaUseCaseTest {

  @Mock
  private VentaRepository ventaRepository;

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private VarianteRepository varianteRepository;

  @Mock
  private ClienteRepository clienteRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private CancelarVentaUseCase cancelarVentaUseCase;

  @Test
  @DisplayName("Cancelar venta restaura stock de producto y variante y revierte LTV/tier del cliente")
  void cancelarVenta_restauraProductoVarianteYRevierteLtv() {
    UUID ventaId = UUID.randomUUID();
    UUID productoId = UUID.randomUUID();
    UUID varianteId = UUID.randomUUID();
    UUID clienteId = UUID.randomUUID();

    Producto producto = new Producto();
    producto.setId(productoId);
    producto.setName("Casaca Drill");
    producto.setStock(5);

    Variante variante = new Variante();
    variante.setId(varianteId);
    variante.setProductId(productoId);
    variante.setSize("L");
    variante.setColor("Azul");
    variante.setStock(1);

    Cliente cliente = new Cliente();
    cliente.setId(clienteId);
    cliente.setTotalPurchases(new BigDecimal("1050.00"));
    cliente.setTier("gold");

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(2);

    Venta venta = new Venta();
    venta.setId(ventaId);
    venta.setSaleNumber("VENTA-0020");
    venta.setStatus("completed");
    venta.setCustomerId(clienteId);
    venta.setTotal(new BigDecimal("200.00"));
    venta.setItems(List.of(item));

    when(ventaRepository.findById(ventaId)).thenReturn(Optional.of(venta));
    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(clienteRepository.findById(clienteId)).thenReturn(Optional.of(cliente));
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = cancelarVentaUseCase.ejecutar(ventaId);

    assertThat(resultado.getStatus()).isEqualTo("cancelled");
    assertThat(producto.getStock()).isEqualTo(7);
    assertThat(variante.getStock()).isEqualTo(3);
    assertThat(cliente.getTotalPurchases()).isEqualByComparingTo(new BigDecimal("850.00"));
    assertThat(cliente.getTier()).isEqualTo("silver");

    verify(productoRepository).save(producto);
    verify(varianteRepository).save(variante);
    verify(clienteRepository).save(cliente);
  }

  @Test
  @DisplayName("Cancelar una venta ya cancelada lanza IllegalStateException sin tocar inventario")
  void cancelarVentaYaCancelada_lanzaIllegalState() {
    UUID ventaId = UUID.randomUUID();
    Venta venta = new Venta();
    venta.setId(ventaId);
    venta.setSaleNumber("VENTA-0021");
    venta.setStatus("cancelled");

    when(ventaRepository.findById(ventaId)).thenReturn(Optional.of(venta));

    assertThatThrownBy(() -> cancelarVentaUseCase.ejecutar(ventaId))
            .isInstanceOf(IllegalStateException.class);

    verify(productoRepository, never()).save(any());
    verify(varianteRepository, never()).save(any());
  }

  @Test
  @DisplayName("Cancelar venta con restoreStock=false conserva el stock, revierte LTV y guarda el motivo")
  void cancelarVentaSinRestaurarStock_conservaStockYGuardaMotivo() {
    UUID ventaId = UUID.randomUUID();
    UUID productoId = UUID.randomUUID();
    UUID clienteId = UUID.randomUUID();

    Cliente cliente = new Cliente();
    cliente.setId(clienteId);
    cliente.setTotalPurchases(new BigDecimal("300.00"));
    cliente.setTier("bronze");

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setId(ventaId);
    venta.setSaleNumber("VENTA-0022");
    venta.setStatus("completed");
    venta.setCustomerId(clienteId);
    venta.setTotal(new BigDecimal("100.00"));
    venta.setNotes("Canal: Tienda");
    venta.setItems(List.of(item));

    when(ventaRepository.findById(ventaId)).thenReturn(Optional.of(venta));
    when(clienteRepository.findById(clienteId)).thenReturn(Optional.of(cliente));
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = cancelarVentaUseCase.ejecutar(ventaId, "Prenda dañada", false);

    assertThat(resultado.getStatus()).isEqualTo("cancelled");
    assertThat(resultado.getNotes()).isEqualTo("Canal: Tienda · Anulación: Prenda dañada");
    assertThat(cliente.getTotalPurchases()).isEqualByComparingTo(new BigDecimal("200.00"));

    verify(productoRepository, never()).findById(any());
    verify(productoRepository, never()).save(any());
    verify(varianteRepository, never()).save(any());
    verify(clienteRepository).save(cliente);
  }

  @Test
  @DisplayName("Cancelar venta inexistente lanza VentaNotFoundException")
  void cancelarVentaInexistente_lanzaNotFound() {
    UUID ventaId = UUID.randomUUID();
    when(ventaRepository.findById(ventaId)).thenReturn(Optional.empty());

    assertThatThrownBy(() -> cancelarVentaUseCase.ejecutar(ventaId))
            .isInstanceOf(VentaNotFoundException.class);
  }
}
