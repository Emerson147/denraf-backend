package com.emersondev.application.usecase;

import com.emersondev.application.usecase.producto.ActualizarProductoUseCase;
import com.emersondev.application.usecase.producto.EliminarProductoUseCase;
import com.emersondev.application.usecase.producto.ObtenerProductosUseCase;
import com.emersondev.domain.model.Producto;
import com.emersondev.domain.model.Variante;
import com.emersondev.domain.repository.ProductoRepository;
import com.emersondev.domain.repository.VarianteRepository;
import com.emersondev.domain.repository.VentaRepository;
import com.emersondev.infrastructure.persistence.entity.ProductoEntity;
import com.emersondev.infrastructure.persistence.entity.VarianteEntity;
import com.emersondev.infrastructure.persistence.mapper.ProductoMapper;
import com.emersondev.infrastructure.persistence.mapper.VarianteMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Ciclo de vida de Producto — Variantes, borrado seguro y @Version")
class ProductoLifecycleUseCaseTest {

  @Mock
  private ProductoRepository productoRepository;

  @Mock
  private VarianteRepository varianteRepository;

  @Mock
  private VentaRepository ventaRepository;

  @InjectMocks
  private ActualizarProductoUseCase actualizarProductoUseCase;

  @InjectMocks
  private EliminarProductoUseCase eliminarProductoUseCase;

  @InjectMocks
  private ObtenerProductosUseCase obtenerProductosUseCase;

  @Test
  @DisplayName("PUT sin campo variants (null) NO borra las variantes existentes ni desincroniza stock")
  void actualizarSinVariantes_conservaVariantesExistentes() {
    UUID productId = UUID.randomUUID();
    Producto existente = new Producto();
    existente.setId(productId);
    existente.setName("Polo Basico");
    existente.setPrice(new BigDecimal("40.00"));
    existente.setCost(new BigDecimal("20.00"));
    existente.setStock(15);
    existente.setVersion(2L);

    Variante v1 = new Variante(UUID.randomUUID(), productId, "M", "Negro", 10, "B1", 1L);
    Variante v2 = new Variante(UUID.randomUUID(), productId, "L", "Blanco", 5, "B2", 1L);

    Producto cambios = new Producto();
    cambios.setName("Polo Basico Premium");
    cambios.setPrice(new BigDecimal("45.00"));

    when(productoRepository.findById(productId)).thenReturn(Optional.of(existente));
    when(varianteRepository.findByProductId(productId)).thenReturn(List.of(v1, v2));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Producto resultado = actualizarProductoUseCase.ejecutar(productId, cambios, null);

    assertThat(resultado.getName()).isEqualTo("Polo Basico Premium");
    assertThat(resultado.getStock()).isEqualTo(15);
    assertThat(resultado.getCost()).isEqualByComparingTo(new BigDecimal("20.00"));
    assertThat(resultado.getVariantes()).hasSize(2);
    verify(varianteRepository, never()).deleteById(any());
  }

  @Test
  @DisplayName("PUT con id de variante existente preserva UUID y @Version sin recrear ni permitir robo entre productos")
  void actualizarConVarianteId_preservaVersionYBloqueaVarianteAjena() {
    UUID productId = UUID.randomUUID();
    UUID varianteExistenteId = UUID.randomUUID();
    UUID varianteAjenaId = UUID.randomUUID();

    Producto existente = new Producto();
    existente.setId(productId);
    existente.setName("Casaca");
    existente.setStock(5);

    Variante enBd = new Variante(varianteExistenteId, productId, "M", "Negro", 5, "C1", 4L);

    Variante entrante = new Variante();
    entrante.setId(varianteExistenteId);
    entrante.setSize("M");
    entrante.setColor("Negro Mate");
    entrante.setStock(9);

    when(productoRepository.findById(productId)).thenReturn(Optional.of(existente));
    when(varianteRepository.findByProductId(productId)).thenReturn(List.of(enBd));
    when(varianteRepository.save(any(Variante.class))).thenAnswer(inv -> inv.getArgument(0));
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    Producto resultado = actualizarProductoUseCase.ejecutar(productId, new Producto(), List.of(entrante));

    assertThat(resultado.getStock()).isEqualTo(9);
    assertThat(enBd.getVersion()).isEqualTo(4L);
    assertThat(enBd.getColor()).isEqualTo("Negro Mate");
    verify(varianteRepository, never()).deleteById(any());

    Variante hijacked = new Variante();
    hijacked.setId(varianteAjenaId);
    hijacked.setSize("S");
    hijacked.setStock(3);

    assertThatThrownBy(() -> actualizarProductoUseCase.ejecutar(productId, new Producto(), List.of(hijacked)))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("no pertenece");
  }

  @Test
  @DisplayName("Eliminar producto con ventas registradas lo archiva (inactive); sin ventas limpia variantes y elimina; reactivar vuelve a active")
  void eliminarProducto_respetaIntegridadReferencial() {
    UUID productId = UUID.randomUUID();
    Producto existente = new Producto();
    existente.setId(productId);
    existente.setName("Polo Historico");
    existente.setStatus("active");

    when(productoRepository.findById(productId)).thenReturn(Optional.of(existente));
    when(ventaRepository.existsByProductId(productId)).thenReturn(true);
    when(productoRepository.save(any(Producto.class))).thenAnswer(inv -> inv.getArgument(0));

    eliminarProductoUseCase.ejecutar(productId);

    assertThat(existente.getStatus()).isEqualTo("inactive");
    verify(productoRepository).save(existente);
    verify(productoRepository, never()).deleteById(any());

    when(varianteRepository.findByProductId(productId)).thenReturn(List.of());
    Producto reactivado = actualizarProductoUseCase.reactivar(productId);
    assertThat(reactivado.getStatus()).isEqualTo("active");

    when(ventaRepository.existsByProductId(productId)).thenReturn(false);
    eliminarProductoUseCase.ejecutar(productId);

    verify(varianteRepository).deleteByProductId(productId);
    verify(productoRepository).deleteById(productId);
  }

  @Test
  @DisplayName("ProductoMapper y VarianteMapper preservan version=null en altas nuevas para JPA isNew()")
  void mappers_preservanVersionNulaEnEntidadesNuevas() {
    ProductoMapper productoMapper = new ProductoMapper();
    VarianteMapper varianteMapper = new VarianteMapper();

    Producto nuevoProducto = new Producto();
    nuevoProducto.setName("Nuevo");
    ProductoEntity pEntity = productoMapper.toEntity(nuevoProducto);
    assertThat(pEntity.getVersion()).isNull();

    Variante nuevaVariante = new Variante();
    nuevaVariante.setSize("S");
    VarianteEntity vEntity = varianteMapper.toEntity(nuevaVariante);
    assertThat(vEntity.getVersion()).isNull();
  }

  @Test
  @DisplayName("ObtenerProductosUseCase carga variantes en 1 sola consulta batch IN (sin N+1)")
  void obtenerTodos_cargaVariantesEnUnaSolaConsultaBatch() {
    UUID id1 = UUID.randomUUID();
    UUID id2 = UUID.randomUUID();
    UUID id3 = UUID.randomUUID();

    Producto p1 = new Producto();
    p1.setId(id1);
    p1.setName("Polo 1");
    Producto p2 = new Producto();
    p2.setId(id2);
    p2.setName("Polo 2");
    Producto p3 = new Producto();
    p3.setId(id3);
    p3.setName("Accesorio sin variantes");

    Variante v1 = new Variante(UUID.randomUUID(), id1, "M", "Negro", 4, "B1", 1L);
    Variante v2 = new Variante(UUID.randomUUID(), id2, "L", "Blanco", 6, "B2", 1L);

    PageRequest pageable = PageRequest.of(0, 10);
    when(productoRepository.findAllPaginado(pageable))
            .thenReturn(new PageImpl<>(List.of(p1, p2, p3), pageable, 3));
    when(varianteRepository.findByProductIds(anyCollection()))
            .thenReturn(List.of(v1, v2));

    Page<Producto> resultado = obtenerProductosUseCase.obtenerTodos(null, pageable);

    assertThat(resultado.getContent()).hasSize(3);
    assertThat(resultado.getContent().get(0).getVariantes()).containsExactly(v1);
    assertThat(resultado.getContent().get(1).getVariantes()).containsExactly(v2);
    assertThat(resultado.getContent().get(2).getVariantes()).isEmpty();

    verify(varianteRepository, times(1)).findByProductIds(anyCollection());
    verify(varianteRepository, never()).findByProductId(any());
  }
}
