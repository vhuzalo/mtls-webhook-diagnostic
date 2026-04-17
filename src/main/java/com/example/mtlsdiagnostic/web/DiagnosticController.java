package com.example.mtlsdiagnostic.web;

import com.example.mtlsdiagnostic.dto.HealthResponse;
import com.example.mtlsdiagnostic.dto.InspectionResponse;
import com.example.mtlsdiagnostic.dto.WebhookResponse;
import com.example.mtlsdiagnostic.service.RequestInspectionService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DiagnosticController {

    private final RequestInspectionService requestInspectionService;
    private final Clock clock;

    @Value("${spring.application.name}")
    private String applicationName;

    public DiagnosticController(RequestInspectionService requestInspectionService, Clock clock) {
        this.requestInspectionService = requestInspectionService;
        this.clock = clock;
    }

    @RequestMapping(
            path = "/webhook",
            method = {
                    RequestMethod.GET,
                    RequestMethod.POST,
                    RequestMethod.PUT,
                    RequestMethod.PATCH,
                    RequestMethod.DELETE,
                    RequestMethod.OPTIONS
            }
    )
    public ResponseEntity<WebhookResponse> webhook(HttpServletRequest request) {
        return ResponseEntity.ok(requestInspectionService.buildWebhookResponse(request));
    }

    @RequestMapping(
            path = "/inspect",
            method = {
                    RequestMethod.GET,
                    RequestMethod.POST,
                    RequestMethod.PUT,
                    RequestMethod.PATCH,
                    RequestMethod.DELETE,
                    RequestMethod.OPTIONS
            }
    )
    public ResponseEntity<InspectionResponse> inspect(HttpServletRequest request) {
        return ResponseEntity.ok(requestInspectionService.buildInspectionResponse(request));
    }

    @GetMapping("/health")
    public ResponseEntity<HealthResponse> health() {
        return ResponseEntity.ok(new HealthResponse(
                "UP",
                applicationName,
                Instant.now(clock).toString()
        ));
    }
}
