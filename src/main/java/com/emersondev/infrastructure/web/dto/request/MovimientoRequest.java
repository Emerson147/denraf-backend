package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record MovimientoRequest(
        @NotBlank(message = "El tipo es obligatorio")
        @Pattern(regexp = "entrada|ajuste", message = "El tipo debe ser 'entrada' o 'ajuste'")
        String type,

        @NotNull(message = "El producto es obligatorio")
        UUID productId,

        UUID varianteId,

        @NotNull(message = "La cantidad es obligatoria")
        @Min(value = 0, message = "La cantidad no puede ser negativa")
        Integer quantity,

        @NotBlank(message = "El motivo es obligatorio")
        @Size(max = 255, message = "El motivo no puede exceder 255 caracteres")
        String reason,

        @Size(max = 150, message = "El proveedor no puede exceder 150 caracteres")
        String supplier,

        @Size(max = 100, message = "La factura no puede exceder 100 caracteres")
        String invoice,

        @PositiveOrZero(message = "El costo unitario no puede ser negativo")
        BigDecimal unitCost,

        @Size(max = 500, message = "Las notas no pueden exceder 500 caracteres")
        String notes
) {
}
