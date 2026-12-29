package com.emersondev.application.usecase.movimiento;

import com.emersondev.domain.model.MovimientoInventario;

import java.util.List;

public record MovimientoLoteRegistradoEvent(
        List<MovimientoInventario> movimientos,
        int stockProductoAntes,
        int stockProductoDespues
) {
}
