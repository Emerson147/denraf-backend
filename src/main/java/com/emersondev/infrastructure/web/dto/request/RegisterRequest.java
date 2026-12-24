package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RegisterRequest {

  @NotBlank(message = "El nombre es obligatorio")
  @Size(max = 120, message = "El nombre no puede exceder 120 caracteres")
  private String nombre;

  @Email(message = "El formato del email no es valido")
  @NotBlank(message = "El email es obligatorio")
  @Size(max = 150, message = "El email no puede exceder 150 caracteres")
  private String email;

  @NotBlank(message = "La contraseña es obligatoria")
  @Size(min = 8, max = 72, message = "La contraseña debe tener entre 8 y 72 caracteres")
  private String password;

  @Pattern(regexp = "ADMIN|VENDOR", message = "El rol debe ser ADMIN o VENDOR")
  private String rol;
}
