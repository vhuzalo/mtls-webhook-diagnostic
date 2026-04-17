package com.example.mtlsdiagnostic.service;

import com.example.mtlsdiagnostic.dto.ClientCertificateSummaryResponse;
import com.example.mtlsdiagnostic.dto.InspectionResponse;
import com.example.mtlsdiagnostic.dto.WebhookResponse;
import com.example.mtlsdiagnostic.model.ClientCertificateEvidence;
import com.example.mtlsdiagnostic.web.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import java.util.Collections;
import java.util.Enumeration;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class RequestInspectionService {

    private final ClientCertificateEvidenceResolver certificateEvidenceResolver;
    private final Clock clock;

    public RequestInspectionService(ClientCertificateEvidenceResolver certificateEvidenceResolver, Clock clock) {
        this.certificateEvidenceResolver = certificateEvidenceResolver;
        this.clock = clock;
    }

    public WebhookResponse buildWebhookResponse(HttpServletRequest request) {
        ClientCertificateEvidence certificateEvidence = certificateEvidenceResolver.resolve(request);

        return new WebhookResponse(
                "ok",
                Instant.now(clock).toString(),
                resolveRequestId(request),
                certificateEvidence.detected(),
                toSummary(certificateEvidence)
        );
    }

    public InspectionResponse buildInspectionResponse(HttpServletRequest request) {
        ClientCertificateEvidence certificateEvidence = certificateEvidenceResolver.resolve(request);

        return new InspectionResponse(
                "ok",
                Instant.now(clock).toString(),
                resolveRequestId(request),
                request.getMethod(),
                request.getRequestURI(),
                request.getQueryString(),
                resolveOriginIp(request),
                resolveForwardedFor(request),
                request.getHeader("Host"),
                extractAllHeaders(request),
                certificateEvidence.detected(),
                toSummary(certificateEvidence)
        );
    }

    public Map<String, String> extractAuditHeaders(HttpServletRequest request) {
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        copyHeaderIfPresent(request, headers, "Host");
        copyHeaderIfPresent(request, headers, "User-Agent");
        copyHeaderIfPresent(request, headers, "Content-Type");
        copyHeaderIfPresent(request, headers, "X-Forwarded-For");
        copyHeaderIfPresent(request, headers, "X-Real-Ip");
        copyHeaderIfPresent(request, headers, "X-Forwarded-Proto");
        copyHeaderIfPresent(request, headers, "X-Request-Id");
        copyHeaderIfPresent(request, headers, "X-Client-Cert-Verify");
        copyHeaderIfPresent(request, headers, "X-Client-Cert-Status");
        return Collections.unmodifiableMap(headers);
    }

    public String resolveOriginIp(HttpServletRequest request) {
        String forwardedFor = resolveForwardedFor(request);
        if (StringUtils.hasText(forwardedFor)) {
            return forwardedFor.split(",")[0].trim();
        }

        String realIp = request.getHeader("X-Real-Ip");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }

        return request.getRemoteAddr();
    }

    public String resolveForwardedFor(HttpServletRequest request) {
        String value = request.getHeader("X-Forwarded-For");
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    public ClientCertificateSummaryResponse toSummary(ClientCertificateEvidence evidence) {
        return new ClientCertificateSummaryResponse(
                evidence.status().name(),
                evidence.present(),
                evidence.verifyResult(),
                evidence.subjectDn(),
                evidence.issuerDn(),
                evidence.serialNumber(),
                evidence.validFrom(),
                evidence.validTo(),
                evidence.fingerprint()
        );
    }

    private Map<String, String> extractAllHeaders(HttpServletRequest request) {
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        Enumeration<String> headerNames = request.getHeaderNames();

        while (headerNames.hasMoreElements()) {
            String headerName = headerNames.nextElement();
            headers.put(headerName, request.getHeader(headerName));
        }

        return Collections.unmodifiableMap(headers);
    }

    private void copyHeaderIfPresent(HttpServletRequest request, Map<String, String> headers, String headerName) {
        String value = request.getHeader(headerName);
        if (StringUtils.hasText(value)) {
            headers.put(headerName, value);
        }
    }

    private String resolveRequestId(HttpServletRequest request) {
        Object requestId = request.getAttribute(RequestIdFilter.REQUEST_ID_ATTRIBUTE);
        if (requestId instanceof String requestIdValue && StringUtils.hasText(requestIdValue)) {
            return requestIdValue;
        }

        String header = request.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        return StringUtils.hasText(header) ? header.trim() : "unknown";
    }
}
