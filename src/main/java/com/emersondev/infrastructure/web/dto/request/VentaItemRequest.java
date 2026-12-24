package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record VentaItemRequest(
        @NotNull(message = "El producto es obligatorio")
        UUID productId,

        UUID varianteId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 1, message = "La cantidad mínima es 1")
        Integer quantity,

        @Size(max = 30, message = "La talla no puede exceder 30 caracteres")
        String size,

        @Size(max = 50, message = "El color no puede exceder 50 caracteres")
        String color
) {
}
