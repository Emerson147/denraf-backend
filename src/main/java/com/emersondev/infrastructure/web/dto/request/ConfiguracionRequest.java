package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ConfiguracionRequest(
        @Size(max = 150, message = "El nombre del negocio no puede exceder 150 caracteres")
        String businessName,

        @Size(max = 30, message = "El RUC no puede exceder 30 caracteres")
        String ruc,

        @Size(max = 255, message = "La direccion no puede exceder 255 caracteres")
        String address,

        @Size(max = 30, message = "El telefono no puede exceder 30 caracteres")
        String phone,

        @Pattern(regexp = "PEN|USD|EUR", message = "La moneda debe ser PEN, USD o EUR")
        String currency,

        @DecimalMin(value = "0.0", message = "El porcentaje de impuesto no puede ser negativo")
        @DecimalMax(value = "100.0", message = "El porcentaje de impuesto no puede superar 100")
        Double taxPercent,

        @Size(max = 300, message = "El pie de ticket no puede exceder 300 caracteres")
        String ticketFooterMessage,

        @Size(max = 500, message = "La URL del logo no puede exceder 500 caracteres")
        @Pattern(regexp = "^$|^https?://\\S+$", message = "La URL del logo debe comenzar con http:// o https://")
        String logoUrl,

        @Size(max = 100, message = "La impresora no puede exceder 100 caracteres")
        String ticketPrinter,

        Boolean autoPrint,
        Boolean emailNotifications,
        Boolean lowStockAlerts,

        @Min(value = 0, message = "El umbral de stock bajo no puede ser negativo")
        Integer lowStockThreshold,

        Boolean allowNegativeStock,

        @DecimalMin(value = "0.01", message = "El tipo de cambio USD debe ser mayor a 0")
        Double exchangeRateUSD,

        @DecimalMin(value = "0.01", message = "El tipo de cambio EUR debe ser mayor a 0")
        Double exchangeRateEUR,

        @Size(max = 500, message = "La URL de Yape no puede exceder 500 caracteres")
        @Pattern(regexp = "^$|^https?://\\S+$", message = "La URL del QR de Yape debe comenzar con http:// o https://")
        String yapeQrUrl,

        @Size(max = 500, message = "La URL de Plin no puede exceder 500 caracteres")
        @Pattern(regexp = "^$|^https?://\\S+$", message = "La URL del QR de Plin debe comenzar con http:// o https://")
        String plinQrUrl,

        @Size(max = 30, message = "El telefono Yape no puede exceder 30 caracteres")
        String yapePhone,

        @Size(max = 30, message = "El telefono Plin no puede exceder 30 caracteres")
        String plinPhone,

        Boolean moduleSizes,
        Boolean moduleColors,
        Boolean moduleBrand,
        Boolean moduleExpiration,
        Boolean moduleSerial,
        Boolean moduleWarranty
) {
}
