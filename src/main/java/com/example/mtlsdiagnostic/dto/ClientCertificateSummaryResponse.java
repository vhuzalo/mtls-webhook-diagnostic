package com.example.mtlsdiagnostic.dto;

public record ClientCertificateSummaryResponse(
        String status,
        boolean present,
        String verifyResult,
        String subjectDn,
        String issuerDn,
        String serialNumber,
        String validFrom,
        String validTo,
        String fingerprint
) {
}
