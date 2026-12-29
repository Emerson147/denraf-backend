package com.emersondev.application.usecase;

import com.emersondev.application.usecase.venta.RegistrarVentaUseCase;
import com.emersondev.application.usecase.venta.VentaRegistradaEvent;
import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.StockInsuficienteException;
import com.emersondev.domain.exception.VarianteNotFoundException;
import com.emersondev.domain.model.Cliente;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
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
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegistrarVentaUseCase — Flujo de ventas e integridad")
class RegistrarVentaUseCaseTest {

  @Mock
  private VentaRepository ventaRepository;

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private VarianteRepository varianteRepository;

  @Mock
  private ClienteRepository clienteRepository;

  @Mock
  private ConfiguracionRepository configuracionRepository;

  @Mock
  private ApplicationEventPublisher eventPublisher;

  @InjectMocks
  private RegistrarVentaUseCase registrarVentaUseCase;

  private UUID productoId;
  private UUID varianteId;
  private Producto producto;
  private Variante variante;

  @BeforeEach
  void setUp() {
    productoId = UUID.randomUUID();
    varianteId = UUID.randomUUID();

    producto = new Producto();
    producto.setId(productoId);
    producto.setName("Casaca Cordelina");
    producto.setCategoria("Casacas");
    producto.setPrice(new BigDecimal("110.00"));
    producto.setCost(new BigDecimal("65.00"));
    producto.setStock(8);
    producto.setStatus("active");

    variante = new Variante();
    variante.setId(varianteId);
    variante.setProductId(productoId);
    variante.setSize("M");
    variante.setColor("Negro");
    variante.setStock(2);
  }

  @Test
  @DisplayName("Venta con variante descuenta ambos stocks, guarda unitCost historico y usa secuencia")
  void ventaConVariante_debeDescontarStockYGuardarCostoHistorico() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setPaymentMethod("yape");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());
    when(ventaRepository.nextSaleSequence()).thenReturn(1L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(varianteRepository.save(any(Variante.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getStatus()).isEqualTo("completed");
    assertThat(resultado.getSaleNumber()).isEqualTo("VENTA-0001");
    assertThat(resultado.getItems()).singleElement().satisfies(procesado -> {
      assertThat(procesado.getVarianteId()).isEqualTo(varianteId);
      assertThat(procesado.getUnitPrice()).isEqualByComparingTo(new BigDecimal("110.00"));
      assertThat(procesado.getUnitCost()).isEqualByComparingTo(new BigDecimal("65.00"));
      assertThat(procesado.getSubtotal()).isEqualByComparingTo(new BigDecimal("110.00"));
    });
    assertThat(variante.getStock()).isEqualTo(1);
    assertThat(producto.getStock()).isEqualTo(7);

    verify(productoRepository).findById(productoId);
    verify(varianteRepository).findById(varianteId);
    verify(varianteRepository).save(variante);
    verify(productoRepository).save(producto);
    verifyNoInteractions(clienteRepository, eventPublisher);
  }

  @Test
  @DisplayName("Venta sin variante descuenta solo producto y usa secuencia atomica")
  void ventaSinVariante_debeDescontarSoloStockDeProducto() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(3);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setPaymentMethod("efectivo");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());
    when(ventaRepository.nextSaleSequence()).thenReturn(10L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getSaleNumber()).isEqualTo("VENTA-0010");
    assertThat(resultado.getTotal()).isEqualByComparingTo(new BigDecimal("330.00"));
    assertThat(producto.getStock()).isEqualTo(5);
    verifyNoInteractions(varianteRepository);
  }

  @Test
  @DisplayName("Venta con descuento usa taxPercent de Configuracion y calcula IGV exacto")
  void ventaConDescuento_debeUsarIgvConfigurado() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(2);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setDiscount(new BigDecimal("20.00"));
    venta.setPaymentMethod("tarjeta");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(configuracionRepository.obtenerConfiguracionGlobal())
            .thenReturn(Optional.of(Configuracion.builder().taxPercent(18.0).build()));
    when(ventaRepository.nextSaleSequence()).thenReturn(5L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(varianteRepository.save(any(Variante.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getSaleNumber()).isEqualTo("VENTA-0005");
    assertThat(resultado.getSubtotal()).isEqualByComparingTo(new BigDecimal("220.00"));
    assertThat(resultado.getTotal()).isEqualByComparingTo(new BigDecimal("200.00"));
    assertThat(resultado.getTax()).isEqualByComparingTo(new BigDecimal("30.51"));
    assertThat(variante.getStock()).isEqualTo(0);
    assertThat(producto.getStock()).isEqualTo(6);
  }

  @Test
  @DisplayName("Descuento mayor al subtotal o negativo es rechazado sin guardar venta")
  void ventaConDescuentoInvalido_debeFallar() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(1);

    Venta ventaExcesiva = new Venta();
    ventaExcesiva.setItems(List.of(item));
    ventaExcesiva.setDiscount(new BigDecimal("500.00"));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(ventaExcesiva))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("descuento");

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Items duplicados del mismo producto/variante validan stock agregado y evitan sobreventa")
  void itemsDuplicadosSuperandoStock_debeLanzarStockInsuficiente() {
    variante.setStock(3);

    VentaItem linea1 = new VentaItem();
    linea1.setProductId(productoId);
    linea1.setVarianteId(varianteId);
    linea1.setQuantity(2);

    VentaItem linea2 = new VentaItem();
    linea2.setProductId(productoId);
    linea2.setVarianteId(varianteId);
    linea2.setQuantity(2);

    Venta venta = new Venta();
    venta.setItems(List.of(linea1, linea2));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(StockInsuficienteException.class);

    verify(ventaRepository, never()).save(any());
    assertThat(variante.getStock()).isEqualTo(3);
  }

  @Test
  @DisplayName("Variante perteneciente a otro producto es rechazada con IllegalArgumentException")
  void varianteDeOtroProducto_debeSerRechazada() {
    variante.setProductId(UUID.randomUUID());

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("no pertenece");

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Producto inactivo no puede venderse")
  void productoInactivo_debeLanzarIllegalState() {
    producto.setStatus("inactive");

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(IllegalStateException.class);

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Venta con vendedor y cliente actualiza LTV y publica evento post-commit para gamificacion")
  void ventaConVendedorYCliente_actualizaLtvYPublicaEvento() {
    UUID vendedorId = UUID.randomUUID();
    UUID clienteId = UUID.randomUUID();

    Cliente cliente = new Cliente();
    cliente.setId(clienteId);
    cliente.setName("Maria Perez");
    cliente.setTotalPurchases(new BigDecimal("420.00"));
    cliente.setTier("nuevo");

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setVendedorId(vendedorId);
    venta.setCustomerId(clienteId);
    venta.setItems(List.of(item));
    venta.setPaymentMethod("yape");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(configuracionRepository.obtenerConfiguracionGlobal()).thenReturn(Optional.empty());
    when(ventaRepository.nextSaleSequence()).thenReturn(1L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(clienteRepository.findById(clienteId)).thenReturn(Optional.of(cliente));
    when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    ArgumentCaptor<VentaRegistradaEvent> eventCaptor = ArgumentCaptor.forClass(VentaRegistradaEvent.class);
    verify(eventPublisher).publishEvent(eventCaptor.capture());
    assertThat(eventCaptor.getValue().vendedorId()).isEqualTo(vendedorId);
    assertThat(eventCaptor.getValue().venta()).isSameAs(resultado);

    verify(clienteRepository).save(cliente);
    assertThat(cliente.getTotalPurchases()).isEqualByComparingTo(new BigDecimal("530.00"));
    assertThat(cliente.getTier()).isEqualTo("silver");
  }

  @Test
  @DisplayName("Producto inexistente lanza ProductoNotFoundException")
  void productoNoExiste_debeLanzarExcepcion() {
    VentaItem item = new VentaItem();
    item.setProductId(UUID.randomUUID());
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(ProductoNotFoundException.class);
  }

  @Test
  @DisplayName("Variante inexistente lanza VarianteNotFoundException")
  void varianteNoEncontrada_debeLanzarVarianteNotFound() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(UUID.randomUUID());
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(VarianteNotFoundException.class);
  }
}
