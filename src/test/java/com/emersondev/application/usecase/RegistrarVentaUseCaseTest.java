package com.emersondev.application.usecase;

import com.emersondev.application.usecase.venta.RegistrarVentaUseCase;
import com.emersondev.domain.exception.ProductoNotFoundException;
import com.emersondev.domain.exception.StockInsuficienteException;
import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.model.Venta;
import com.emersondev.domain.model.VentaItem;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.domain.service.GamificationDomainService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("RegistrarVentaUseCase — Flujo de ventas")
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
  private GamificationDomainService gamificationDomainService;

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
  @DisplayName("Venta con variante descuenta stock de variante y producto")
  void ventaConVariante_debeDescontarStockDeVarianteYProducto() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setPaymentMethod("yape");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(ventaRepository.countAll()).thenReturn(0L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(varianteRepository.save(any(Variante.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getStatus()).isEqualTo("completed");
    assertThat(resultado.getSaleNumber()).isEqualTo("VENTA-0001");
    assertThat(resultado.getCreatedAt()).isNotNull();
    assertThat(resultado.getItems()).singleElement().satisfies(procesado -> {
      assertThat(procesado.getProductName()).isEqualTo("Casaca Cordelina");
      assertThat(procesado.getSize()).isEqualTo("M");
      assertThat(procesado.getColor()).isEqualTo("Negro");
      assertThat(procesado.getUnitPrice()).isEqualByComparingTo(new BigDecimal("110.00"));
      assertThat(procesado.getSubtotal()).isEqualByComparingTo(new BigDecimal("110.00"));
    });
    assertThat(variante.getStock()).isEqualTo(1);
    assertThat(producto.getStock()).isEqualTo(7);

    verify(varianteRepository).save(variante);
    verify(productoRepository).save(producto);
    verifyNoInteractions(clienteRepository, gamificationDomainService);
  }

  @Test
  @DisplayName("Venta sin variante descuenta solo stock del producto")
  void ventaSinVariante_debeDescontarSoloStockDeProducto() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(3);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setPaymentMethod("efectivo");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(ventaRepository.countAll()).thenReturn(9L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getSaleNumber()).isEqualTo("VENTA-0010");
    assertThat(resultado.getTotal()).isEqualByComparingTo(new BigDecimal("330.00"));
    assertThat(producto.getStock()).isEqualTo(5);

    verify(productoRepository).save(producto);
    verifyNoInteractions(varianteRepository);
  }

  @Test
  @DisplayName("Venta con descuento calcula total e IGV correctamente")
  void ventaConDescuento_debeCalcularTotalEIgvCorrectamente() {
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
    when(ventaRepository.countAll()).thenReturn(4L);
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
  @DisplayName("Venta con vendedor y cliente notifica gamificacion y actualiza LTV")
  void ventaConVendedorYCliente_debeNotificarGamificacionYActualizarLtv() {
    UUID vendedorId = UUID.randomUUID();
    UUID clienteId = UUID.randomUUID();

    Cliente cliente = new Cliente();
    cliente.setId(clienteId);
    cliente.setName("Maria Perez");
    cliente.setTotalPurchases(new BigDecimal("250.00"));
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
    when(ventaRepository.countAll()).thenReturn(0L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(clienteRepository.findById(clienteId)).thenReturn(Optional.of(cliente));
    when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    verify(gamificationDomainService).verificarLogros(eq(vendedorId), eq(resultado));
    verify(clienteRepository).save(cliente);
    assertThat(cliente.getTotalPurchases()).isEqualByComparingTo(new BigDecimal("360.00"));
    assertThat(cliente.getTier()).isEqualTo("silver");
  }

  @Test
  @DisplayName("Producto inexistente lanza ProductoNotFoundException sin guardar venta")
  void productoNoExiste_debeLanzarExcepcion() {
    VentaItem item = new VentaItem();
    item.setProductId(UUID.randomUUID());
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(ProductoNotFoundException.class);

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Stock de variante insuficiente lanza StockInsuficienteException")
  void stockVarianteInsuficiente_debeLanzarExcepcion() {
    variante.setStock(2);

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(5);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(StockInsuficienteException.class);

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Stock de producto insuficiente sin variante lanza StockInsuficienteException")
  void stockProductoInsuficiente_debeLanzarExcepcion() {
    producto.setStock(2);

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setQuantity(3);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(StockInsuficienteException.class);

    verify(ventaRepository, never()).save(any());
  }

  @Test
  @DisplayName("Stock exacto permite la venta y deja stock de variante en cero")
  void stockExacto_debePermitirVentaYDejarStockEnCero() {
    variante.setStock(2);

    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(varianteId);
    item.setQuantity(2);

    Venta venta = new Venta();
    venta.setItems(List.of(item));
    venta.setPaymentMethod("efectivo");

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(varianteId)).thenReturn(Optional.of(variante));
    when(ventaRepository.countAll()).thenReturn(0L);
    when(ventaRepository.save(any(Venta.class))).thenAnswer(inv -> inv.getArgument(0));
    when(varianteRepository.save(any(Variante.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Venta resultado = registrarVentaUseCase.ejecutar(venta);

    assertThat(resultado.getStatus()).isEqualTo("completed");
    assertThat(variante.getStock()).isEqualTo(0);
    assertThat(producto.getStock()).isEqualTo(6);
    verify(ventaRepository).save(any(Venta.class));
  }

  @Test
  @DisplayName("Variante inexistente lanza excepcion sin guardar venta")
  void varianteNoEncontrada_debeLanzarExcepcion() {
    VentaItem item = new VentaItem();
    item.setProductId(productoId);
    item.setVarianteId(UUID.randomUUID());
    item.setQuantity(1);

    Venta venta = new Venta();
    venta.setItems(List.of(item));

    when(productoRepository.findById(productoId)).thenReturn(Optional.of(producto));
    when(varianteRepository.findById(any())).thenReturn(Optional.empty());

    assertThatThrownBy(() -> registrarVentaUseCase.ejecutar(venta))
            .isInstanceOf(RuntimeException.class)
            .hasMessageContaining("Variante no encontrada");

    verify(ventaRepository, never()).save(any());
  }
}
