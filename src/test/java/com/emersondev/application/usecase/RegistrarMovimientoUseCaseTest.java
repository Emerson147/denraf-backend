package com.emersondev.application.usecase;

import com.emersondev.application.usecase.movimiento.RegistrarMovimientoUseCase;
import com.emersondev.domain.model.MovimientoInventario;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.MovimientoRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegistrarMovimientoUseCase — Sincronizacion de stock y validaciones")
class RegistrarMovimientoUseCaseTest {

  @Mock
  private MovimientoRepository movimientoRepository;

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private VarianteRepository varianteRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private RegistrarMovimientoUseCase registrarMovimientoUseCase;

  @Test
  @DisplayName("Entrada en variante sincroniza stock de variante y producto padre y usa secuencia")
  void entradaEnVariante_sincronizaProductoPadre() {
    UUID productId = UUID.randomUUID();
    UUID varianteId = UUID.randomUUID();

    Producto producto = new Producto();
    producto.setId(productId);
    producto.setName("Polo");
    producto.setStock(10);

    Variante variante = new Variante(varianteId, productId, "M", "Rojo", 4, "B1", 1L);

    MovimientoInventario mov = new MovimientoInventario();
    mov.setType("entrada");
    mov.setProductId(productId);
    mov.setVarianteId(varianteId);
    mov.setQuantity(6);
    mov.setUnitCost(new BigDecimal("15.50"));
    mov.setReason("Reposicion");

    when(productoRepository.findById(productId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(movimientoRepository.nextMovementSequence("entrada")).thenReturn(7L);
    when(movimientoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    MovimientoInventario guardado = registrarMovimientoUseCase.ejecutar(mov);

    assertThat(guardado.getMovementNumber()).isEqualTo("ENTR-0007");
    assertThat(guardado.getQuantityBefore()).isEqualTo(4);
    assertThat(guardado.getQuantityAfter()).isEqualTo(10);
    assertThat(guardado.getTotalCost()).isEqualByComparingTo(new BigDecimal("93.00"));
    assertThat(variante.getStock()).isEqualTo(10);
    assertThat(producto.getStock()).isEqualTo(16);
    verify(productoRepository).save(producto);
    verify(varianteRepository).save(variante);
  }

  @Test
  @DisplayName("Ajuste calcula totalCost sobre el delta real y sincroniza stock del producto")
  void ajusteEnVariante_calculaCostoSobreDeltaYSincronizaProducto() {
    UUID productId = UUID.randomUUID();
    UUID varianteId = UUID.randomUUID();

    Producto producto = new Producto();
    producto.setId(productId);
    producto.setName("Casaca");
    producto.setStock(12);

    Variante variante = new Variante(varianteId, productId, "L", "Negro", 8, "B2", 1L);

    MovimientoInventario mov = new MovimientoInventario();
    mov.setType("ajuste");
    mov.setProductId(productId);
    mov.setVarianteId(varianteId);
    mov.setQuantity(5); // delta = -3
    mov.setUnitCost(new BigDecimal("50.00"));
    mov.setReason("Conteo fisico");

    when(productoRepository.findById(productId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(movimientoRepository.nextMovementSequence("ajuste")).thenReturn(2L);
    when(movimientoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    MovimientoInventario guardado = registrarMovimientoUseCase.ejecutar(mov);

    assertThat(guardado.getMovementNumber()).isEqualTo("AJUS-0002");
    assertThat(guardado.getTotalCost()).isEqualByComparingTo(new BigDecimal("150.00"));
    assertThat(variante.getStock()).isEqualTo(5);
    assertThat(producto.getStock()).isEqualTo(9);
  }

  @Test
  @DisplayName("Tipo desconocido o cantidades negativas son rechazadas sin persistir")
  void tipoOCantidadInvalida_debeLanzarIllegalArgument() {
    MovimientoInventario invalidoTipo = new MovimientoInventario();
    invalidoTipo.setType("salida");
    invalidoTipo.setProductId(UUID.randomUUID());
    invalidoTipo.setQuantity(2);

    assertThatThrownBy(() -> registrarMovimientoUseCase.ejecutar(invalidoTipo))
            .isInstanceOf(IllegalArgumentException.class);

    MovimientoInventario negativo = new MovimientoInventario();
    negativo.setType("ajuste");
    negativo.setProductId(UUID.randomUUID());
    negativo.setQuantity(-1);

    assertThatThrownBy(() -> registrarMovimientoUseCase.ejecutar(negativo))
            .isInstanceOf(IllegalArgumentException.class);

    verify(movimientoRepository, never()).save(any());
  }
}
