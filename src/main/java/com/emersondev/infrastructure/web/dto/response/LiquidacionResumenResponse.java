package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;

public record LiquidacionResumenResponse(
        BigDecimal totalCapital,
        BigDecimal capitalActivo,
        BigDecimal capitalLento,
        BigDecimal capitalCongelado,
        BigDecimal metaLiberacion,
        BigDecimal ratioLiquidez,
        Long productosCongelados,
        Long productosLentos,
        Long productosActivos
) {
}
