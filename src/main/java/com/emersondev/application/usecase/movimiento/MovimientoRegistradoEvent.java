package com.emersondev.application.usecase.movimiento;

import com.emersondev.domain.model.MovimientoInventario;

public record MovimientoRegistradoEvent(
        MovimientoInventario movimiento,
        int stockProductoAntes,
        int stockProductoDespues
) {
}
