package com.paypulse.frontier.kya.controller;

import com.paypulse.frontier.kya.entity.KyaExecutionAuditEntity;
import com.paypulse.frontier.kya.entity.KyaMandateEntity;
import com.paypulse.frontier.kya.model.*;
import com.paypulse.frontier.kya.service.KyaBenchmarkService;
import com.paypulse.frontier.kya.service.KyaMandateService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/api/v1/kya")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class KyaMandateController {

    private final KyaMandateService mandateService;
    private final KyaBenchmarkService benchmarkService;

    /**
     * Human Principal issues a Root Mandate to an AI Agent.
     */
    @PostMapping("/mandates/issue-root")
    public ResponseEntity<KyaMandate> issueRootMandate(
            @RequestParam("issuerId") String issuerId,
            @RequestParam("subjectAgentId") String subjectAgentId,
            @RequestBody MandateScope scope,
            @RequestParam(name = "expiryHours", defaultValue = "24") long expiryHours) {
        Instant expiry = Instant.now().plusSeconds(expiryHours * 3600);
        KyaMandate mandate = mandateService.issueRootMandate(issuerId, subjectAgentId, scope, expiry);
        return ResponseEntity.ok(mandate);
    }

    /**
     * Parent Agent delegates an attenuated sub-mandate to a Child Agent.
     */
    @PostMapping("/mandates/delegate")
    public ResponseEntity<KyaMandate> delegateSubMandate(
            @RequestParam("parentMandateId") String parentMandateId,
            @RequestParam("delegatingAgentId") String delegatingAgentId,
            @RequestParam("subjectAgentId") String subjectAgentId,
            @RequestBody MandateScope childScope,
            @RequestParam(name = "expiryHours", defaultValue = "12") long expiryHours) {
        Instant expiry = Instant.now().plusSeconds(expiryHours * 3600);
        KyaMandate mandate = mandateService.delegateSubMandate(parentMandateId, delegatingAgentId, subjectAgentId, childScope, expiry);
        return ResponseEntity.ok(mandate);
    }

    /**
     * Explicitly revokes a mandate (instantly invalidates all downstream sub-agents).
     */
    @PostMapping("/mandates/revoke")
    public ResponseEntity<Map<String, Object>> revokeMandate(
            @RequestParam("mandateId") String mandateId,
            @RequestParam("revokedBy") String revokedBy,
            @RequestParam("reason") String reason) {
        mandateService.revokeMandate(mandateId, revokedBy, reason);
        return ResponseEntity.ok(Map.of(
                "status", "MANDATE_REVOKED",
                "mandateId", mandateId,
                "revokedBy", revokedBy,
                "reason", reason
        ));
    }

    /**
     * Bank Clearing Gateway endpoint verifying cryptographic delegation chain and monotonic bounds.
     */
    @PostMapping("/verify-and-execute")
    public ResponseEntity<KyaVerificationVerdict> verifyAndExecute(@Valid @RequestBody ExecutionRequest request) {
        log.info("REST KYA verification requested for payment [{}]", request.getPaymentId());
        KyaVerificationVerdict verdict = mandateService.verifyAndAuthorize(request);
        return ResponseEntity.ok(verdict);
    }

    /**
     * Retrieve all active and historic mandates.
     */
    @GetMapping("/mandates")
    public ResponseEntity<List<KyaMandateEntity>> getAllMandates() {
        return ResponseEntity.ok(mandateService.getAllMandates());
    }

    /**
     * Retrieve a specific mandate by ID.
     */
    @GetMapping("/mandates/{id}")
    public ResponseEntity<KyaMandateEntity> getMandate(@PathVariable("id") String id) {
        return mandateService.getMandate(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retrieve recent execution audits.
     */
    @GetMapping("/audits")
    public ResponseEntity<List<KyaExecutionAuditEntity>> getRecentAudits() {
        return ResponseEntity.ok(mandateService.getRecentAudits());
    }

    /**
     * Run an honest empirical benchmark measuring KYA chain verification latency.
     */
    @PostMapping("/benchmark")
    public ResponseEntity<KyaBenchmarkResult> runBenchmark(
            @RequestParam(name = "iterations", defaultValue = "100") int iterations) {
        log.info("REST KYA benchmark requested with iterations={}", iterations);
        KyaBenchmarkResult result = benchmarkService.runBenchmark(iterations);
        return ResponseEntity.ok(result);
    }
}
