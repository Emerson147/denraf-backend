package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.UUID;

@Getter
@Setter
public class MovimientoRequest {

  @NotBlank(message = "El tipo es obligatorio")
  @Pattern(regexp = "entrada|ajuste", message = "El tipo debe ser 'entrada' o 'ajuste'")
  private String type;

  @NotNull(message = "El producto es obligatorio")
  private UUID productId;

  private UUID varianteId;

  @NotNull(message = "La cantidad es obligatoria")
  @Min(value = 0, message = "La cantidad no puede ser negativa")
  private Integer quantity;

  @NotBlank(message = "El motivo es obligatorio")
  private String reason;

  private String supplier;
  private String invoice;

  @PositiveOrZero(message = "El costo unitario no puede ser negativo")
  private BigDecimal unitCost;

  private String createdBy;
  private String notes;
}
