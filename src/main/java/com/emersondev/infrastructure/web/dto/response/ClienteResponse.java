package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ClienteResponse(
        UUID id,
        String name,
        String phone,
        String email,
        String address,
        BigDecimal totalPurchases,
        LocalDateTime lastPurchaseDate,
        String tier,
        List<String> preferences,
        LocalDateTime createdAt
) {
}
