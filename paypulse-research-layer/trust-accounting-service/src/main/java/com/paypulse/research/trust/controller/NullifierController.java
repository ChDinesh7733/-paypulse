package com.paypulse.research.trust.controller;

import com.paypulse.research.trust.config.CorrelationIdFilter;
import com.paypulse.research.trust.model.dto.NullifierSpendRequest;
import com.paypulse.research.trust.model.dto.NullifierSpendResponse;
import com.paypulse.research.trust.service.NullifierService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/research/trust/nullifiers")
@RequiredArgsConstructor
@Tag(name = "Nullifier Engine", description = "Cryptographic nullifier-based double-spend and replay prevention")
public class NullifierController {

    private final NullifierService nullifierService;

    @PostMapping("/verify-and-spend")
    @Operation(summary = "Verify nullifier is unspent and atomically record spend", description = "Rejects replay attacks with HTTP 409 Conflict if nullifier was already spent.")
    public ResponseEntity<NullifierSpendResponse> verifyAndSpend(
            @Valid @RequestBody NullifierSpendRequest request,
            @RequestHeader(value = CorrelationIdFilter.CORRELATION_ID_HEADER, required = false) String headerCorrelationId
    ) {
        String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (correlationId == null) {
            correlationId = headerCorrelationId != null ? headerCorrelationId : "CORR-MANUAL";
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(nullifierService.verifyAndSpend(request, correlationId));
    }
}
