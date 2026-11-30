package com.paypulse.research.rollback.controller;

import com.paypulse.research.rollback.config.CorrelationIdFilter;
import com.paypulse.research.rollback.model.dto.RollbackAuditSummaryDto;
import com.paypulse.research.rollback.model.dto.RollbackDecisionResponse;
import com.paypulse.research.rollback.model.dto.RollbackSubmissionRequest;
import com.paypulse.research.rollback.model.entity.RollbackPolicyEntity;
import com.paypulse.research.rollback.service.RollbackGovernanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/research/rollback")
@RequiredArgsConstructor
@Tag(name = "Rollback Governance", description = "Risk-bounded rollback policy evaluation & Saga compensating reversal")
public class RollbackGovernanceController {

    private final RollbackGovernanceService governanceService;

    @PostMapping("/evaluate-and-execute")
    @Operation(summary = "Submit dispute attestation and evaluate rollback governance", description = "Evaluates the 5 governance dimensions, distinguishing non-delivery from unsatisfactory delivery, executing Saga reversal or routing to adjudication.")
    public ResponseEntity<RollbackDecisionResponse> evaluateAndExecute(
            @Valid @RequestBody RollbackSubmissionRequest request,
            @RequestHeader(value = CorrelationIdFilter.CORRELATION_ID_HEADER, required = false) String headerCorrelationId
    ) {
        String correlationId = MDC.get(CorrelationIdFilter.CORRELATION_ID_MDC_KEY);
        if (correlationId == null) {
            correlationId = headerCorrelationId != null ? headerCorrelationId : "CORR-RB-MANUAL";
        }
        return ResponseEntity.status(HttpStatus.OK).body(governanceService.evaluateAndExecuteRollback(request, correlationId));
    }

    @GetMapping("/requests/{requestId}")
    @Operation(summary = "Fetch rollback decision & evidence by request ID")
    public ResponseEntity<RollbackDecisionResponse> getRequestById(@PathVariable String requestId) {
        return ResponseEntity.ok(governanceService.getRequestById(requestId));
    }

    @GetMapping("/audit-summary")
    @Operation(summary = "Audit summary of all rollback pathways and total compensated USD")
    public ResponseEntity<RollbackAuditSummaryDto> getAuditSummary() {
        return ResponseEntity.ok(governanceService.getAuditSummary());
    }

    @GetMapping("/policies")
    @Operation(summary = "List active versioned YAML governance policies")
    public ResponseEntity<List<RollbackPolicyEntity>> listPolicies() {
        return ResponseEntity.ok(governanceService.listPolicies());
    }
}
