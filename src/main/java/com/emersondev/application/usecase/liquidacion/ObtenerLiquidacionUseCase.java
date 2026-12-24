package com.emersondev.application.usecase.liquidacion;

import com.emersondev.domain.model.EstadoLiquidacion;
import com.emersondev.domain.model.LiquidacionProducto;
import com.emersondev.domain.model.ResumenLiquidacion;
import com.emersondev.domain.service.LiquidacionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ObtenerLiquidacionUseCase {

  private final LiquidacionService liquidacionService;

  public LiquidacionCompleta obtenerCompleta() {
    List<LiquidacionProducto> items = liquidacionService.calcularLiquidacion();
    ResumenLiquidacion resumen = liquidacionService.calcularResumen(items);
    return new LiquidacionCompleta(resumen, items);
  }

  public List<LiquidacionProducto> obtenerPorEstado(EstadoLiquidacion estado) {
    return liquidacionService.calcularLiquidacion().stream()
            .filter(item -> estado.name().equals(item.getEstado()))
            .toList();
  }

  public ResumenLiquidacion obtenerResumen() {
    List<LiquidacionProducto> items = liquidacionService.calcularLiquidacion();
    return liquidacionService.calcularResumen(items);
  }

  public record LiquidacionCompleta(
          ResumenLiquidacion resumen,
          List<LiquidacionProducto> items
  ) {
  }
}
