package com.example.mtlsdiagnostic.service;

import com.example.mtlsdiagnostic.model.ClientCertificateEvidence;
import com.example.mtlsdiagnostic.model.ClientCertificateStatus;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class ClientCertificateEvidenceResolver {

    public ClientCertificateEvidence resolve(HttpServletRequest request) {
        String subjectDn = header(request, "X-Client-Cert-Subject");
        String issuerDn = header(request, "X-Client-Cert-Issuer");
        String serialNumber = header(request, "X-Client-Cert-Serial");
        String validFrom = header(request, "X-Client-Cert-Valid-From");
        String validTo = header(request, "X-Client-Cert-Valid-To");
        String verifyResult = defaultIfBlank(header(request, "X-Client-Cert-Verify"), "NONE");
        String fingerprint = header(request, "X-Client-Cert-Fingerprint");
        boolean present = parsePresentFlag(header(request, "X-Client-Cert-Present"))
                || StringUtils.hasText(subjectDn)
                || StringUtils.hasText(serialNumber)
                || StringUtils.hasText(fingerprint);
        ClientCertificateStatus status = resolveStatus(
                header(request, "X-Client-Cert-Status"),
                verifyResult,
                present
        );

        return new ClientCertificateEvidence(
                status,
                present,
                verifyResult,
                subjectDn,
                issuerDn,
                serialNumber,
                validFrom,
                validTo,
                fingerprint
        );
    }

    private ClientCertificateStatus resolveStatus(String internalStatusHeader, String verifyResult, boolean present) {
        if (StringUtils.hasText(internalStatusHeader)) {
            try {
                return ClientCertificateStatus.valueOf(internalStatusHeader.trim().toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException ignored) {
                // Fall back to derived status.
            }
        }

        if (!present) {
            return ClientCertificateStatus.ABSENT;
        }

        if ("SUCCESS".equalsIgnoreCase(verifyResult)) {
            return ClientCertificateStatus.PRESENT;
        }

        return ClientCertificateStatus.INVALID;
    }

    private boolean parsePresentFlag(String rawValue) {
        if (!StringUtils.hasText(rawValue)) {
            return false;
        }

        String normalized = rawValue.trim().toLowerCase(Locale.ROOT);
        return "true".equals(normalized) || "1".equals(normalized) || "yes".equals(normalized);
    }

    private String header(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        if (!StringUtils.hasText(value)) {
            return null;
        }

        return value.trim();
    }

    private String defaultIfBlank(String value, String fallback) {
        return StringUtils.hasText(value) ? value : fallback;
    }
}
