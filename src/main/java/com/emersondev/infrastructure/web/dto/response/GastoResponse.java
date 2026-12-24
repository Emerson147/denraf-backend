package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

public record GastoResponse(
        UUID id,
        String description,
        BigDecimal amount,
        String category,
        String categoryLabel,
        String receipt,
        UUID userId,
        LocalDateTime createdAt
) {
}
