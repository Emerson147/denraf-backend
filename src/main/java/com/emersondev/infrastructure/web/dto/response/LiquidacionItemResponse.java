package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record LiquidacionItemResponse(
        UUID productoId,
        String nombre,
        String categoria,
        Integer stock,
        BigDecimal costo,
        BigDecimal precioActual,
        Integer diasSinVender,
        Integer feriasSinVender,
        Double rotacionPorFeria,
        String estado,
        BigDecimal precioConDescuento20,
        BigDecimal precioConDescuento30,
        BigDecimal precioConDescuento40,
        BigDecimal precioCongelado,
        BigDecimal capitalCongelado,
        BigDecimal potencialRecuperacion
) {
}
