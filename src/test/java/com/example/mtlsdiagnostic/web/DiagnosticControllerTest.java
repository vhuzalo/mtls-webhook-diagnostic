package com.example.mtlsdiagnostic.web;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DiagnosticControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void healthShouldReturnUp() throws Exception {
        mockMvc.perform(get("/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("mtls-webhook-diagnostic"));
    }

    @Test
    void inspectShouldExposeInternalCertificateHeadersInResponse() throws Exception {
        mockMvc.perform(post("/inspect")
                        .header("X-Request-Id", "req-123")
                        .header("X-Forwarded-For", "203.0.113.50")
                        .header("X-Client-Cert-Present", "true")
                        .header("X-Client-Cert-Status", "PRESENT")
                        .header("X-Client-Cert-Verify", "SUCCESS")
                        .header("X-Client-Cert-Subject", "CN=Santander Client,O=Banco")
                        .header("X-Client-Cert-Issuer", "CN=Example CA,O=Example")
                        .header("X-Client-Cert-Serial", "ABC123")
                        .header("X-Client-Cert-Valid-From", "Apr 17 00:00:00 2026 GMT")
                        .header("X-Client-Cert-Valid-To", "Apr 17 23:59:59 2027 GMT")
                        .header("X-Client-Cert-Fingerprint", "AA:BB:CC"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Request-Id", "req-123"))
                .andExpect(jsonPath("$.requestId").value("req-123"))
                .andExpect(jsonPath("$.originIp").value("203.0.113.50"))
                .andExpect(jsonPath("$.clientCertDetected").value(true))
                .andExpect(jsonPath("$.clientCertSummary.status").value("PRESENT"))
                .andExpect(jsonPath("$.clientCertSummary.subjectDn").value("CN=Santander Client,O=Banco"));
    }

    @Test
    void webhookShouldReturnOkEvenWhenCertificateIsAbsent() throws Exception {
        mockMvc.perform(post("/webhook").header("X-Request-Id", "req-no-cert"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ok"))
                .andExpect(jsonPath("$.requestId").value("req-no-cert"))
                .andExpect(jsonPath("$.clientCertDetected").value(false))
                .andExpect(jsonPath("$.clientCertSummary.status").value("ABSENT"));
    }
}
