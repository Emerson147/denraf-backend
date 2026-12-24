package com.emersondev.application.usecase.gasto;

import com.emersondev.domain.model.CategoriaGasto;
import com.emersondev.domain.model.Gasto;
import com.emersondev.domain.repository.GastoRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

@Slf4j
@Service
@RequiredArgsConstructor
public class RegistrarGastoUseCase {

  private static final ZoneId ZONA_PERU = ZoneId.of("America/Lima");

  private final GastoRepository gastoRepository;

  @Transactional
  public Gasto ejecutar(Gasto gasto) {
    log.info("Registrando gasto: {} - S/ {}",
            gasto.getDescription(), gasto.getAmount());

    gasto.setCategory(CategoriaGasto.fromCode(gasto.getCategory()).getCode());
    gasto.setCreatedAt(LocalDateTime.now(ZONA_PERU));

    Gasto registrado = gastoRepository.save(gasto);
    log.info("Gasto registrado con id: {}", registrado.getId());
    return registrado;
  }
}
