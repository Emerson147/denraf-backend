package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateUserRequest(
        @Size(min = 1, max = 120, message = "El nombre debe tener entre 1 y 120 caracteres")
        String nombre,

        @Email(message = "El formato del email no es valido")
        @Size(max = 150, message = "El email no puede exceder 150 caracteres")
        String email,

        @Pattern(regexp = "ADMIN|VENDOR", message = "El rol debe ser ADMIN o VENDOR")
        String rol,

        @Pattern(regexp = "^$|.{8,72}", message = "La contraseña debe tener entre 8 y 72 caracteres")
        String password
) {
}
