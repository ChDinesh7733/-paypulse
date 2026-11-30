package com.paypulse.research.trust.controller;

import com.paypulse.research.trust.config.CorrelationIdFilter;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyRequest;
import com.paypulse.research.trust.model.dto.BalanceBandVerifyResponse;
import com.paypulse.research.trust.service.BalanceBandService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/research/trust/balance-bands")
@RequiredArgsConstructor
@Tag(name = "Supervisor Balance Bands", description = "Cryptographic commitment validation and supervisory liquidity range checking")
public class BalanceBandController {

    private final BalanceBandService balanceBandService;

    @PostMapping("/verify-range")
    @Operation(summary = "Verify balance band commitment and supervisory range", description = "Verifies cryptographic binding and range: bandLowerUsd <= balance <= bandUpperUsd")
    public ResponseEntity<BalanceBandVerifyResponse> verifyRange(
            @Valid @RequestBody BalanceBandVerifyRequest request,
            @RequestHeader(value = CorrelationIdFilter.CORRELATION_ID_HEADER, required = false) String headerCorrelationId
    ) {
        String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (correlationId == null) {
            correlationId = headerCorrelationId != null ? headerCorrelationId : "CORR-MANUAL";
        }
        return ResponseEntity.ok(balanceBandService.verifyBalanceBand(request, correlationId));
    }
}
