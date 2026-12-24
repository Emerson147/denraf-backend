package com.emersondev.infrastructure.web.dto.response;

import java.util.List;

public record LiquidacionResponse(
        LiquidacionResumenResponse resumen,
        List<LiquidacionItemResponse> productos
) {
}
