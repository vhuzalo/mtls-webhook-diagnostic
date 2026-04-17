package com.example.mtlsdiagnostic.filter;

import com.example.mtlsdiagnostic.model.ClientCertificateEvidence;
import com.example.mtlsdiagnostic.service.ClientCertificateEvidenceResolver;
import com.example.mtlsdiagnostic.service.RequestInspectionService;
import com.example.mtlsdiagnostic.web.RequestIdFilter;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class AuditLoggingFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(AuditLoggingFilter.class);

    private final ClientCertificateEvidenceResolver certificateEvidenceResolver;
    private final RequestInspectionService requestInspectionService;
    private final ObjectMapper objectMapper;

    public AuditLoggingFilter(
            ClientCertificateEvidenceResolver certificateEvidenceResolver,
            RequestInspectionService requestInspectionService,
            ObjectMapper objectMapper
    ) {
        this.certificateEvidenceResolver = certificateEvidenceResolver;
        this.requestInspectionService = requestInspectionService;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        Instant start = Instant.now();

        try {
            filterChain.doFilter(request, response);
        } finally {
            logRequest(request, response, Duration.between(start, Instant.now()).toMillis());
        }
    }

    private void logRequest(HttpServletRequest request, HttpServletResponse response, long durationMs) {
        ClientCertificateEvidence certificateEvidence = certificateEvidenceResolver.resolve(request);
        String requestId = response.getHeader(RequestIdFilter.REQUEST_ID_HEADER);
        Map<String, String> auditHeaders = requestInspectionService.extractAuditHeaders(request);

        LOGGER.info(
                "audit requestId={} method={} path={} status={} remoteIp={} forwardedFor={} host={} certStatus={} certPresent={} certVerify={} certSubject=\"{}\" certIssuer=\"{}\" certSerial={} certValidFrom=\"{}\" certValidTo=\"{}\" certFingerprint={} durationMs={} headers={}",
                safe(requestId),
                request.getMethod(),
                request.getRequestURI(),
                response.getStatus(),
                safe(requestInspectionService.resolveOriginIp(request)),
                safe(requestInspectionService.resolveForwardedFor(request)),
                safe(request.getHeader("Host")),
                certificateEvidence.status(),
                certificateEvidence.present(),
                safe(certificateEvidence.verifyResult()),
                safe(certificateEvidence.subjectDn()),
                safe(certificateEvidence.issuerDn()),
                safe(certificateEvidence.serialNumber()),
                safe(certificateEvidence.validFrom()),
                safe(certificateEvidence.validTo()),
                safe(certificateEvidence.fingerprint()),
                durationMs,
                toJson(auditHeaders)
        );
    }

    private String toJson(Map<String, String> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return "{\"serializationError\":\"" + exception.getClass().getSimpleName() + "\"}";
        }
    }

    private String safe(String value) {
        return StringUtils.hasText(value) ? value : "n/a";
    }
}
