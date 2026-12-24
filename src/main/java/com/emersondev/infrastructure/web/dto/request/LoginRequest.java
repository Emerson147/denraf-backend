package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginRequest {

  @NotBlank(message = "El email es obligatorio")
  @Email(message = "El formato del email no es valido")
  @Size(max = 150, message = "El email no puede exceder 150 caracteres")
  private String email;

  @NotBlank(message = "La contraseña es obligatoria")
  @Size(max = 72, message = "La contraseña no puede exceder 72 caracteres")
  private String password;
}
