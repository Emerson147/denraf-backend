package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record VarianteRequest(
        UUID id,

        @NotBlank(message = "La talla es obligatoria")
        @Size(max = 30, message = "La talla no puede exceder 30 caracteres")
        String size,

        @Size(max = 50, message = "El color no puede exceder 50 caracteres")
        String color,

        @NotNull(message = "El stock de la variante es obligatorio")
        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        @Size(max = 100, message = "El codigo de barras no puede exceder 100 caracteres")
        String barcode
) {
}
