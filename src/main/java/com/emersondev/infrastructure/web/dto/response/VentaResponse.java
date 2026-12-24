package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record VentaResponse(
        UUID id,
        String saleNumber,
        UUID userId,
        UUID vendedorId,
        UUID customerId,
        List<VentaItemResponse> items,
        BigDecimal subtotal,
        BigDecimal discount,
        BigDecimal tax,
        BigDecimal total,
        String paymentMethod,
        String status,
        String notes,
        String createdBy,
        LocalDateTime createdAt,
        Integer totalItems
) {
}
