package com.emersondev.infrastructure.web.dto.response;

public record AuthResponse(
        String token,
        String id,
        String email,
        String nombre,
        String rol,
        long expiresIn
) {
}
