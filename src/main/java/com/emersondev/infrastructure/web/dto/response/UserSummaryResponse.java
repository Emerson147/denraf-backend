package com.emersondev.infrastructure.web.dto.response;

public record UserSummaryResponse(
        String id,
        String nombre,
        String email,
        String rol
) {
}
