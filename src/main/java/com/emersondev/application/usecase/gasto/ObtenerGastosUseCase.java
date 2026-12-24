package com.emersondev.application.usecase.gasto;

import com.emersondev.domain.exception.GastoNotFoundException;
import com.emersondev.domain.model.Gasto;
import com.emersondev.domain.repository.GastoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerGastosUseCase {

  private final GastoRepository gastoRepository;

  public List<Gasto> obtenerTodos() {
    return gastoRepository.findAll();
  }

  public Gasto obtenerPorId(UUID id) {
    return gastoRepository.findById(id)
            .orElseThrow(() -> new GastoNotFoundException(id.toString()));
  }

  public List<Gasto> obtenerPorCategoria(String category) {
    return gastoRepository.findByCategory(category);
  }

  public List<Gasto> obtenerPorFecha(LocalDateTime desde, LocalDateTime hasta) {
    return gastoRepository.findByFecha(desde, hasta);
  }
}
