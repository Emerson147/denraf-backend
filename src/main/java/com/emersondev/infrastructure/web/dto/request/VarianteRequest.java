package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class VarianteRequest {

  private UUID id;

  @NotBlank(message = "La talla es obligatoria")
  private String size;

  private String color;

  @NotNull(message = "El stock de la variante es obligatorio")
  @Min(value = 0, message = "El stock no puede ser negativo")
  private Integer stock;

  private String barcode;
}
