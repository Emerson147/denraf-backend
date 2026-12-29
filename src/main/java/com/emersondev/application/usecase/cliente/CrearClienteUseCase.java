package com.emersondev.application.usecase.cliente;

import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class CrearClienteUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final ClienteRepository clienteRepository;

  @Transactional
  public Cliente ejecutar(Cliente cliente) {
    cliente.normalizarCampos();
    log.info("Creando nuevo cliente: {}", cliente.getName());

    String claveTelefono = Cliente.normalizarTelefonoClave(cliente.getPhone());
    if (claveTelefono != null) {
      clienteRepository.findByNormalizedPhone(claveTelefono).ifPresent(existente -> {
        throw new IllegalStateException(
                "Ya existe un cliente registrado con ese número de celular: " + existente.getName());
      });
    }

    if (cliente.getTier() == null) {
      cliente.setTier("nuevo");
    }
    if (cliente.getTotalPurchases() == null) {
      cliente.setTotalPurchases(BigDecimal.ZERO);
    }
    cliente.setCreatedAt(LocalDateTime.now(ZONA_PERU));

    Cliente creado = clienteRepository.save(cliente);
    log.info("Cliente creado con id: {}", creado.getId());
    return creado;
  }
}