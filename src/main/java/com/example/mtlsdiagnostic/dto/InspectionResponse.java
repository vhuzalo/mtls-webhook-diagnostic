package com.example.mtlsdiagnostic.dto;

import java.util.Map;

public record InspectionResponse(
        String status,
        String timestamp,
        String requestId,
        String method,
        String path,
        String queryString,
        String originIp,
        String forwardedFor,
        String host,
        Map<String, String> headers,
        boolean clientCertDetected,
        ClientCertificateSummaryResponse clientCertSummary
) {
}
