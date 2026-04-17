package com.example.mtlsdiagnostic.dto;

public record HealthResponse(
        String status,
        String service,
        String timestamp
) {
}
