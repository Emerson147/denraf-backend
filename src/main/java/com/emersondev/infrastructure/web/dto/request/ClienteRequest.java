package com.emersondev.infrastructure.web.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ClienteRequest(
        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 150, message = "El nombre no puede exceder 150 caracteres")
        String name,

        @Size(max = 30, message = "El telefono no puede exceder 30 caracteres")
        String phone,

        @Email(message = "El formato del email no es valido")
        @Size(max = 150, message = "El email no puede exceder 150 caracteres")
        String email,

        @Size(max = 255, message = "La direccion no puede exceder 255 caracteres")
        String address,

        List<String> preferences
) {
}
