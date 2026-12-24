package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VentaRequest {

  private UUID userId;
  private UUID vendedorId;
  private UUID customerId;

  @NotEmpty(message = "La venta debe tener al menos un item")
  @Valid
  private List<VentaItemRequest> items;

  @PositiveOrZero(message = "El descuento no puede ser negativo")
  private BigDecimal discount;

  @PositiveOrZero(message = "El impuesto no puede ser negativo")
  private BigDecimal tax;

  @NotBlank(message = "El metodo de pago es obligatorio")
  private String paymentMethod;

  private String notes;
  private String createdBy;
}
