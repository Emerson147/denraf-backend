package com.emersondev.application.usecase;

import com.emersondev.application.usecase.movimiento.MovimientoLoteRegistradoEvent;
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
    assertThat(guardado.getSize()).isEqualTo("M");
    assertThat(guardado.getColor()).isEqualTo("Rojo");
    assertThat(guardado.getQuantityBefore()).isEqualTo(4);
    assertThat(guardado.getQuantityAfter()).isEqualTo(10);
    assertThat(guardado.getTotalCost()).isEqualByComparingTo(new BigDecimal("93.00"));
    assertThat(variante.getStock()).isEqualTo(10);
    assertThat(producto.getStock()).isEqualTo(16);
    assertThat(producto.getCost()).isEqualByComparingTo(new BigDecimal("15.50"));
    assertThat(producto.getUpdatedAt()).isNotNull();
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

  @Test
  @DisplayName("Ejecutar lote actualiza multiples variantes atomicamente y publica 1 solo evento consolidado")
  void ejecutarLote_actualizaMultiplesVariantesYEmiteUnSoloEvento() {
    UUID productId = UUID.randomUUID();
    UUID varS = UUID.randomUUID();
    UUID varM = UUID.randomUUID();

    Producto producto = new Producto();
    producto.setId(productId);
    producto.setName("Polera Oversize");
    producto.setStock(10);
    producto.setCost(BigDecimal.ZERO);

    Variante vS = new Variante(varS, productId, "S", "Crudo", 4, "B-S", 1L);
    Variante vM = new Variante(varM, productId, "M", "Negro", 6, "B-M", 1L);

    MovimientoInventario m1 = new MovimientoInventario();
    m1.setType("entrada");
    m1.setProductId(productId);
    m1.setVarianteId(varS);
    m1.setQuantity(3);
    m1.setUnitCost(new BigDecimal("48.00"));
    m1.setReason("Compra mayorista");

    MovimientoInventario m2 = new MovimientoInventario();
    m2.setType("entrada");
    m2.setProductId(productId);
    m2.setVarianteId(varM);
    m2.setQuantity(5);
    m2.setUnitCost(new BigDecimal("48.00"));
    m2.setReason("Compra mayorista");

    when(productoRepository.findById(productId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varS)).thenReturn(Optional.of(vS));
    when(varianteRepository.findById(varM)).thenReturn(Optional.of(vM));
    when(movimientoRepository.nextMovementSequence("entrada")).thenReturn(11L, 12L);
    when(movimientoRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    java.util.List<MovimientoInventario> guardados = registrarMovimientoUseCase.ejecutarLote(
            java.util.List.of(m1, m2));

    assertThat(guardados).hasSize(2);
    assertThat(vS.getStock()).isEqualTo(7);
    assertThat(vM.getStock()).isEqualTo(11);
    assertThat(producto.getStock()).isEqualTo(18);
    assertThat(producto.getCost()).isEqualByComparingTo(new BigDecimal("48.00"));
    verify(eventPublisher).publishEvent(any(MovimientoLoteRegistradoEvent.class));
  }

  @Test
  @DisplayName("Bloquea movimiento sin varianteId cuando el producto gestiona stock por variantes")
  void movimientoSinVariante_enProductoConVariantes_debeFallar() {
    UUID productId = UUID.randomUUID();
    Producto producto = new Producto();
    producto.setId(productId);
    producto.setName("Pantalon");
    producto.setStock(5);

    Variante existente = new Variante(UUID.randomUUID(), productId, "30", "Azul", 5, "B1", 1L);

    when(productoRepository.findById(productId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findByProductId(productId)).thenReturn(java.util.List.of(existente));

    MovimientoInventario sinVariante = new MovimientoInventario();
    sinVariante.setType("entrada");
    sinVariante.setProductId(productId);
    sinVariante.setQuantity(4);
    sinVariante.setReason("Ingreso");

    assertThatThrownBy(() -> registrarMovimientoUseCase.ejecutar(sinVariante))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("varianteId");

    verify(movimientoRepository, never()).save(any());
  }
}
