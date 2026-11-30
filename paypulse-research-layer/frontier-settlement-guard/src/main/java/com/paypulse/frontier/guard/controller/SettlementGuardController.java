package com.paypulse.frontier.guard.controller;

import com.paypulse.frontier.guard.entity.SettlementGuardAuditLogEntity;
import com.paypulse.frontier.guard.model.BenchmarkResult;
import com.paypulse.frontier.guard.model.GuardRequest;
import com.paypulse.frontier.guard.model.GuardVerdict;
import com.paypulse.frontier.guard.service.GuardBenchmarkService;
import com.paypulse.frontier.guard.service.SettlementGuardService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * REST API for the SMT/Z3 Settlement Guard.
 * Evaluates mathematical invariant proofs before any transaction commits to the ledger.
 */
@Slf4j
@RestController
@RequestMapping("/api/v1/guard")
@RequiredArgsConstructor
@CrossOrigin(origins = "*")
public class SettlementGuardController {

    private final SettlementGuardService guardService;
    private final GuardBenchmarkService benchmarkService;

    /**
     * Pre-commit verification endpoint.
     * Evaluates SMT-LIB2 / QF_LRA formulas against payment invariants.
     */
    @PostMapping("/verify")
    public ResponseEntity<GuardVerdict> verify(@Valid @RequestBody GuardRequest request) {
        log.info("REST verification requested for transaction [{}]", request.getTransactionId());
        GuardVerdict verdict = guardService.verifyAndAudit(request);
        return ResponseEntity.ok(verdict);
    }

    /**
     * Benchmark execution endpoint.
     * Runs empirical latency sweeps and returns p50, p90, and p95 metrics.
     */
    @PostMapping("/benchmark")
    public ResponseEntity<BenchmarkResult> runBenchmark(
            @RequestParam(name = "iterations", defaultValue = "100") int iterations) {
        log.info("REST benchmark requested with iterations={}", iterations);
        BenchmarkResult result = benchmarkService.runBenchmark(iterations);
        return ResponseEntity.ok(result);
    }

    /**
     * Retrieve paginated proof audit log records.
     */
    @GetMapping("/audits")
    public ResponseEntity<Page<SettlementGuardAuditLogEntity>> getAudits(
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        Page<SettlementGuardAuditLogEntity> audits = guardService.getAudits(
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        return ResponseEntity.ok(audits);
    }

    /**
     * Retrieve a specific audit log by transaction ID.
     */
    @GetMapping("/audits/{transactionId}")
    public ResponseEntity<SettlementGuardAuditLogEntity> getAuditByTransactionId(
            @PathVariable("transactionId") String transactionId) {
        return guardService.getAuditByTransactionId(transactionId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retrieve aggregate system statistics (total verified, proven UNSAT safe rate, active logic).
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getSystemStats() {
        return ResponseEntity.ok(guardService.getSystemStats());
    }
}
