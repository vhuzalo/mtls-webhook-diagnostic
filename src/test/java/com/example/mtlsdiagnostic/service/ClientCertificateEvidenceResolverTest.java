package com.example.mtlsdiagnostic.service;

import com.example.mtlsdiagnostic.model.ClientCertificateStatus;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class ClientCertificateEvidenceResolverTest {

    private final ClientCertificateEvidenceResolver resolver = new ClientCertificateEvidenceResolver();

    @Test
    void shouldMarkCertificateAsAbsentWhenInternalHeadersAreMissing() {
        MockHttpServletRequest request = new MockHttpServletRequest();

        var evidence = resolver.resolve(request);

        assertThat(evidence.status()).isEqualTo(ClientCertificateStatus.ABSENT);
        assertThat(evidence.present()).isFalse();
        assertThat(evidence.verifyResult()).isEqualTo("NONE");
    }

    @Test
    void shouldMarkCertificateAsPresentWhenNginxReportsSuccessfulVerification() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Client-Cert-Present", "true");
        request.addHeader("X-Client-Cert-Status", "PRESENT");
        request.addHeader("X-Client-Cert-Verify", "SUCCESS");
        request.addHeader("X-Client-Cert-Subject", "CN=Santander Client,O=Banco");
        request.addHeader("X-Client-Cert-Issuer", "CN=Example CA,O=Example");
        request.addHeader("X-Client-Cert-Serial", "0123456789");
        request.addHeader("X-Client-Cert-Valid-From", "Apr 17 00:00:00 2026 GMT");
        request.addHeader("X-Client-Cert-Valid-To", "Apr 17 23:59:59 2027 GMT");
        request.addHeader("X-Client-Cert-Fingerprint", "AA:BB:CC");

        var evidence = resolver.resolve(request);

        assertThat(evidence.status()).isEqualTo(ClientCertificateStatus.PRESENT);
        assertThat(evidence.present()).isTrue();
        assertThat(evidence.subjectDn()).isEqualTo("CN=Santander Client,O=Banco");
        assertThat(evidence.fingerprint()).isEqualTo("AA:BB:CC");
    }

    @Test
    void shouldMarkCertificateAsInvalidWhenCertificateIsPresentButVerificationFailed() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Client-Cert-Present", "true");
        request.addHeader("X-Client-Cert-Verify", "FAILED:self signed certificate");
        request.addHeader("X-Client-Cert-Subject", "CN=Unknown Client,O=Unknown");

        var evidence = resolver.resolve(request);

        assertThat(evidence.status()).isEqualTo(ClientCertificateStatus.INVALID);
        assertThat(evidence.present()).isTrue();
        assertThat(evidence.verifyResult()).isEqualTo("FAILED:self signed certificate");
    }
}
