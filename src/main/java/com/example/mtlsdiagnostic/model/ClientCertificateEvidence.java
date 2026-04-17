package com.example.mtlsdiagnostic.model;

public record ClientCertificateEvidence(
        ClientCertificateStatus status,
        boolean present,
        String verifyResult,
        String subjectDn,
        String issuerDn,
        String serialNumber,
        String validFrom,
        String validTo,
        String fingerprint
) {

    public boolean detected() {
        return present;
    }

    public String compactSummary() {
        if (!present) {
            return "Client certificate ABSENT";
        }

        return "Client certificate " + status
                + " verify=" + blankToNotAvailable(verifyResult)
                + " subject=" + blankToNotAvailable(subjectDn)
                + " issuer=" + blankToNotAvailable(issuerDn)
                + " serial=" + blankToNotAvailable(serialNumber)
                + " validFrom=" + blankToNotAvailable(validFrom)
                + " validTo=" + blankToNotAvailable(validTo)
                + " fingerprint=" + blankToNotAvailable(fingerprint);
    }

    private String blankToNotAvailable(String value) {
        return (value == null || value.isBlank()) ? "n/a" : value;
    }
}
