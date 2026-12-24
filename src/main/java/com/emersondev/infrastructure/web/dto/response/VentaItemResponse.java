package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record VentaItemResponse(
        UUID id,
        UUID productId,
        UUID varianteId,
        String productName,
        Integer quantity,
        String size,
        String color,
        BigDecimal unitPrice,
        BigDecimal subtotal
) {
}
