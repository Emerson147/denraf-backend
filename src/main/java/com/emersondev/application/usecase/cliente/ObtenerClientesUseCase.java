package com.emersondev.application.usecase.cliente;

import com.emersondev.domain.model.Cliente;
import com.emersondev.domain.repository.ClienteRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerClientesUseCase {

  private final ClienteRepository clienteRepository;

  public Page<Cliente> obtenerTodos(String tier, Pageable pageable) {
    return (tier != null && !tier.isBlank())
            ? clienteRepository.findByTierPaginado(tier.trim(), pageable)
            : clienteRepository.findAllPaginado(pageable);
  }

  public Page<Cliente> obtenerTodos(String tier, String search, Pageable pageable) {
    String searchLimpio = (search != null && !search.isBlank()) ? search.trim() : null;
    if (searchLimpio == null) {
      return obtenerTodos(tier, pageable);
    }
    String tierLimpio = (tier != null && !tier.isBlank()) ? tier.trim() : null;
    return clienteRepository.findByFiltros(tierLimpio, searchLimpio, pageable);
  }

  public Optional<Cliente> obtenerPorId(UUID id) {
    return clienteRepository.findById(id);
  }

  public List<Cliente> obtenerPorTier(String tier) {
    return clienteRepository.findByTier(tier);
  }

  public Optional<Cliente> obtenerPorTelefono(String phone) {
    return clienteRepository.findByPhone(phone);
  }
}
