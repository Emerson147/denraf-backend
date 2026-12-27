package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Size;

public record CancelarVentaRequest(
        @Size(max = 250, message = "El motivo de anulacion no puede exceder 250 caracteres")
        String reason,

        Boolean restoreStock
) {
}
