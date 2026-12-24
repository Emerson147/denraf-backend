package com.emersondev.domain.model;

import java.math.BigDecimal;

public record ResumenLiquidacion(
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
