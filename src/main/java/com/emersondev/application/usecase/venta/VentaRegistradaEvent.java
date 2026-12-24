package com.emersondev.application.usecase.venta;

import com.emersondev.domain.model.Venta;

import java.util.UUID;

public record VentaRegistradaEvent(UUID vendedorId, Venta venta) {
}
