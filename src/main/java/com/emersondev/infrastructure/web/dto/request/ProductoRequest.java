package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record ProductoRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 200, message = "El nombre no puede exceder 200 caracteres")
        String name,

        @Size(max = 100, message = "La categoria no puede exceder 100 caracteres")
        String category,

        @Size(max = 100, message = "La marca no puede exceder 100 caracteres")
        String brand,

        @NotNull(message = "El precio es obligatorio")
        @DecimalMin(value = "0.01", message = "El precio debe ser mayor a 0")
        BigDecimal price,

        @PositiveOrZero(message = "El costo no puede ser negativo")
        BigDecimal cost,

        @Min(value = 0, message = "El stock no puede ser negativo")
        Integer stock,

        @Min(value = 0, message = "El stock minimo no puede ser negativo")
        Integer minStock,

        List<String> sizes,
        List<String> colors,

        @Size(max = 500, message = "La URL de imagen no puede exceder 500 caracteres")
        String image,

        @Size(max = 100, message = "El codigo de barras no puede exceder 100 caracteres")
        String barcode,

        @Pattern(regexp = "active|inactive", message = "El estado debe ser 'active' o 'inactive'")
        String status,

        @Valid
        List<VarianteRequest> variants
) {
}
