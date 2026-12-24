package com.emersondev.infrastructure.web.mapper;

import com.emersondev.domain.model.Cliente;
import com.emersondev.infrastructure.web.dto.request.ClienteRequest;
import com.emersondev.infrastructure.web.dto.response.ClienteResponse;
import org.springframework.stereotype.Component;

@Component
public class ClienteDtoMapper {

  public Cliente toDomain(ClienteRequest request) {
    if (request == null) {
      return null;
    }

    Cliente cliente = new Cliente();
    cliente.setName(request.name());
    cliente.setPhone(request.phone());
    cliente.setEmail(request.email());
    cliente.setAddress(request.address());
    cliente.setPreferences(request.preferences());
    return cliente;
  }

  public ClienteResponse toResponse(Cliente cliente) {
    if (cliente == null) {
      return null;
    }

    return new ClienteResponse(
            cliente.getId(),
            cliente.getName(),
            cliente.getPhone(),
            cliente.getEmail(),
            cliente.getAddress(),
            cliente.getTotalPurchases(),
            cliente.getLastPurchaseDate(),
            cliente.getTier(),
            cliente.getPreferences(),
            cliente.getCreatedAt()
    );
  }
}
