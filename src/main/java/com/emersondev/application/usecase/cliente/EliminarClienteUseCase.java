package com.emersondev.application.usecase.cliente;

import com.emersondev.domain.exception.ClienteNotFoundException;
import com.emersondev.domain.repository.ClienteRepository;
import com.emersondev.domain.repository.VentaRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class EliminarClienteUseCase {

  private final ClienteRepository clienteRepository;
  private final VentaRepository ventaRepository;

  @Transactional
  public void ejecutar(UUID id) {
    if (!clienteRepository.existsById(id)) {
      throw new ClienteNotFoundException(id.toString());
    }

    ventaRepository.desvincularClienteDeVentas(id);
    clienteRepository.deleteById(id);
    log.info("Cliente eliminado y desvinculado de ventas historicas: {}", id);
  }
}
