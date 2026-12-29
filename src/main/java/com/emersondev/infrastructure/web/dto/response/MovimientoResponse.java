package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record MovimientoResponse(
        UUID id,
        String movementNumber,
        String type,
        UUID productId,
        UUID varianteId,
        String productName,
        String size,
        String color,
        Integer quantity,
        Integer quantityBefore,
        Integer quantityAfter,
        String reason,
        String supplier,
        String invoice,
        BigDecimal unitCost,
        BigDecimal totalCost,
        String createdBy,
        String notes,
        LocalDateTime createdAt
) {
}
