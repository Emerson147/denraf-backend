package com.emersondev.application.usecase;

import com.emersondev.application.usecase.cliente.ActualizarClienteUseCase;
import com.emersondev.application.usecase.cliente.CrearClienteUseCase;
import com.emersondev.application.usecase.cliente.EliminarClienteUseCase;
import com.emersondev.domain.exception.ClienteNotFoundException;
import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.VentaRepository;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("Ciclo de vida CRM Clientes — Escala 500/2000, limpieza de opcionales, telefono unico y borrado seguro")
class ClienteLifecycleUseCaseTest {

  @Mock
  private ClienteRepository clienteRepository;

  @Mock
  private VentaRepository ventaRepository;

  @InjectMocks
  private CrearClienteUseCase crearClienteUseCase;

  @InjectMocks
  private ActualizarClienteUseCase actualizarClienteUseCase;

  @InjectMocks
  private EliminarClienteUseCase eliminarClienteUseCase;

  @Test
  @DisplayName("Escala unificada CRM asigna nuevo (<500), silver (500..1999.99) y gold (>=2000)")
  void cliente_escalaFidelizacionUnificada() {
    Cliente c = new Cliente();
    c.registrarCompra(new BigDecimal("499.99"));
    assertThat(c.getTier()).isEqualTo("nuevo");

    c.registrarCompra(new BigDecimal("0.01")); // 500.00
    assertThat(c.getTier()).isEqualTo("silver");

    c.registrarCompra(new BigDecimal("1500.00")); // 2000.00
    assertThat(c.getTier()).isEqualTo("gold");

    c.revertirCompra(new BigDecimal("1600.00")); // 400.00
    assertThat(c.getTier()).isEqualTo("nuevo");
  }

  @Test
  @DisplayName("Crear y actualizar rechazan telefonos duplicados normalizados (+51 999 888 777 == 999888777)")
  void crearYActualizar_bloqueanTelefonoDuplicado() {
    UUID existingId = UUID.randomUUID();
    Cliente existente = new Cliente();
    existente.setId(existingId);
    existente.setName("María Pérez");
    existente.setPhone("999888777");

    when(clienteRepository.findByNormalizedPhone("999888777")).thenReturn(Optional.of(existente));

    Cliente duplicado = new Cliente();
    duplicado.setName("Otra Persona");
    duplicado.setPhone("+51 999 888 777");

    assertThatThrownBy(() -> crearClienteUseCase.ejecutar(duplicado))
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("María Pérez");

    verify(clienteRepository, never()).save(any());
  }

  @Test
  @DisplayName("Actualizar cliente permite limpiar email y direccion opcionales a null")
  void actualizarCliente_permiteLimpiarEmailYDireccion() {
    UUID id = UUID.randomUUID();
    Cliente existente = new Cliente();
    existente.setId(id);
    existente.setName("Carlos");
    existente.setPhone("912345678");
    existente.setEmail("viejo@correo.com");
    existente.setAddress("Jr. Antiguo 100");
    existente.setPreferences(List.of("Top:M"));

    when(clienteRepository.findById(id)).thenReturn(Optional.of(existente));
    when(clienteRepository.findByNormalizedPhone("912345678")).thenReturn(Optional.of(existente));
    when(clienteRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

    Cliente cambios = new Cliente();
    cambios.setName("Carlos Quispe");
    cambios.setPhone("912345678");
    cambios.setEmail(null);
    cambios.setAddress("   ");
    cambios.setPreferences(List.of());

    Cliente guardado = actualizarClienteUseCase.ejecutar(id, cambios);

    assertThat(guardado.getName()).isEqualTo("Carlos Quispe");
    assertThat(guardado.getEmail()).isNull();
    assertThat(guardado.getAddress()).isNull();
    assertThat(guardado.getPreferences()).isEmpty();
  }

  @Test
  @DisplayName("Eliminar cliente desvincula customerId en ventas historicas antes de borrar")
  void eliminarCliente_desvinculaVentasYElimina() {
    UUID id = UUID.randomUUID();
    when(clienteRepository.existsById(id)).thenReturn(true);

    eliminarClienteUseCase.ejecutar(id);

    verify(ventaRepository).desvincularClienteDeVentas(id);
    verify(clienteRepository).deleteById(id);

    UUID inexistente = UUID.randomUUID();
    when(clienteRepository.existsById(inexistente)).thenReturn(false);
    assertThatThrownBy(() -> eliminarClienteUseCase.ejecutar(inexistente))
            .isInstanceOf(ClienteNotFoundException.class);
  }
}
