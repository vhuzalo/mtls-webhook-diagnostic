package com.example.mtlsdiagnostic.dto;

public record WebhookResponse(
        String status,
        String timestamp,
        String requestId,
        boolean clientCertDetected,
        ClientCertificateSummaryResponse clientCertSummary
) {
}
