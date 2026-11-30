package com.paypulse.research.trust.controller;

import com.paypulse.research.trust.config.CorrelationIdFilter;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyRequest;
import com.paypulse.research.trust.model.dto.SpendingAuthorityVerifyResponse;
import com.paypulse.research.trust.service.SpendingAuthorityService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/research/trust/authority")
@RequiredArgsConstructor
@Tag(name = "Spending Authority", description = "Ed25519 cryptographic spending authority signature verification & limit enforcement")
public class SpendingAuthorityController {

    private final SpendingAuthorityService spendingAuthorityService;

    @PostMapping("/verify-signature")
    @Operation(summary = "Verify Ed25519 digital signature of spending authority", description = "Validates non-repudiation, checking registered key validity, spending limit, and cryptographic signature")
    public ResponseEntity<SpendingAuthorityVerifyResponse> verifySignature(
            @Valid @RequestBody SpendingAuthorityVerifyRequest request,
            @RequestHeader(value = CorrelationIdFilter.CORRELATION_ID_HEADER, required = false) String headerCorrelationId
    ) {
        String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (correlationId == null) {
            correlationId = headerCorrelationId != null ? headerCorrelationId : "CORR-MANUAL";
        }
        return ResponseEntity.ok(spendingAuthorityService.verifyAuthoritySignature(request, correlationId));
    }
}
