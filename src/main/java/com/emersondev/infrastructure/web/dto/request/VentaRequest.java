package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record VentaRequest(
        UUID customerId,

        @NotEmpty(message = "La venta debe tener al menos un item")
        @Valid
        List<VentaItemRequest> items,

        @PositiveOrZero(message = "El descuento no puede ser negativo")
        BigDecimal discount,

        @PositiveOrZero(message = "El impuesto no puede ser negativo")
        BigDecimal tax,

        @NotBlank(message = "El metodo de pago es obligatorio")
        @Size(max = 50, message = "El metodo de pago no puede exceder 50 caracteres")
        String paymentMethod,

        @Size(max = 500, message = "Las notas no pueden exceder 500 caracteres")
        String notes
) {
}
