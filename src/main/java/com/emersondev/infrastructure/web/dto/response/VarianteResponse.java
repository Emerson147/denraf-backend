package com.emersondev.infrastructure.web.dto.response;

import java.util.UUID;

public record VarianteResponse(
        UUID id,
        UUID productId,
        String size,
        String color,
        Integer stock,
        String barcode,
        boolean tieneStock
) {
}
