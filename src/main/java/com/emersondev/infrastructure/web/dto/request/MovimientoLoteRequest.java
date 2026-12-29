package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record MovimientoLoteRequest(
        @NotEmpty(message = "El lote debe incluir al menos un movimiento")
        @Size(max = 100, message = "El lote no puede superar 100 líneas por operación")
        List<@Valid MovimientoRequest> items
) {
}
