package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GastoRequest(
        @NotBlank(message = "La descripción es obligatoria")
        @Size(max = 255, message = "La descripción no puede exceder 255 caracteres")
        String description,

        @NotNull(message = "El monto es obligatorio")
        @DecimalMin(value = "0.01", message = "El monto debe ser mayor a 0")
        BigDecimal amount,

        @Pattern(regexp = "rent|utilities|supplies|salary|other",
                message = "La categoria debe ser rent, utilities, supplies, salary u other")
        String category,

        @Size(max = 255, message = "El comprobante no puede exceder 255 caracteres")
        String receipt
) {
}
