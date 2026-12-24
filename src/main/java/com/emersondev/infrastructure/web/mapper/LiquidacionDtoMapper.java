package com.emersondev.infrastructure.web.mapper;

import com.emersondev.domain.model.LiquidacionProducto;
import com.emersondev.domain.model.ResumenLiquidacion;
import com.emersondev.infrastructure.web.dto.response.LiquidacionItemResponse;
import com.emersondev.infrastructure.web.dto.response.LiquidacionResumenResponse;
import org.springframework.stereotype.Component;

@Component
public class LiquidacionDtoMapper {

  public LiquidacionItemResponse toItemResponse(LiquidacionProducto liq) {
    return new LiquidacionItemResponse(
            liq.getProducto().getId(),
            liq.getProducto().getName(),
            liq.getProducto().getCategoria(),
            liq.getProducto().getStock(),
            liq.getProducto().getCost(),
            liq.getProducto().getPrice(),
            liq.getDiasSinVender(),
            liq.getFeriasSinVender(),
            liq.getRotacionPorFeria(),
            liq.getEstado(),
            liq.getPrecioConDescuento20(),
            liq.getPrecioConDescuento30(),
            liq.getPrecioConDescuento40(),
            liq.getPrecioCongelado(),
            liq.getCapitalCongelado(),
            liq.getPotencialRecuperacion()
    );
  }

  public LiquidacionResumenResponse toResumenResponse(ResumenLiquidacion resumen) {
    return new LiquidacionResumenResponse(
            resumen.totalCapital(),
            resumen.capitalActivo(),
            resumen.capitalLento(),
            resumen.capitalCongelado(),
            resumen.metaLiberacion(),
            resumen.ratioLiquidez(),
            resumen.productosCongelados(),
            resumen.productosLentos(),
            resumen.productosActivos()
    );
  }
}
