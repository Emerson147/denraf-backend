package com.emersondev.infrastructure.web.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record ProductoResponse(
        UUID id,
        String name,
        String category,
        String brand,
        BigDecimal price,
        BigDecimal cost,
        Integer stock,
        Integer minStock,
        List<String> sizes,
        List<String> colors,
        String image,
        String barcode,
        String status,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        boolean stockBajo,
        BigDecimal ganancia,
        List<VarianteResponse> variants
) {
}
