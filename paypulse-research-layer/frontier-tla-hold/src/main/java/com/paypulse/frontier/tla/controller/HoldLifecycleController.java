package com.paypulse.frontier.tla.controller;

import com.paypulse.frontier.tla.entity.FormalHoldEntity;
import com.paypulse.frontier.tla.entity.HoldCaptureEntity;
import com.paypulse.frontier.tla.entity.HoldTransitionAuditEntity;
import com.paypulse.frontier.tla.entity.ModelCheckReportEntity;
import com.paypulse.frontier.tla.model.FormalHold;
import com.paypulse.frontier.tla.model.HoldBenchmarkResult;
import com.paypulse.frontier.tla.model.HoldTransitionVerdict;
import com.paypulse.frontier.tla.model.StateSpaceExplorationResult;
import com.paypulse.frontier.tla.service.HoldBenchmarkService;
import com.paypulse.frontier.tla.service.HoldLifecycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/holds")
@RequiredArgsConstructor
@Tag(name = "TLA+ Hold Lifecycle", description = "Machine-checked pre-authorization hold state transitions and model checking")
public class HoldLifecycleController {

    private final HoldLifecycleService holdService;
    private final HoldBenchmarkService benchmarkService;

    public record AuthorizeHoldRequest(
            String accountId,
            String merchantId,
            String currency,
            BigDecimal initialBalance,
            BigDecimal amount,
            Integer ttlSeconds
    ) {}

    public record CaptureHoldRequest(
            BigDecimal amount,
            Boolean isFinal
    ) {}

    public record ModelCheckRequest(
            Integer initialBalance,
            Integer maxHoldAmount
    ) {}

    public record BenchmarkRequest(
            Integer iterations
    ) {}

    public record HoldDetailResponse(
            FormalHold hold,
            List<HoldTransitionAuditEntity> audits,
            List<HoldCaptureEntity> captures
    ) {}

    @PostMapping("/authorize")
    @Operation(summary = "Authorize a new hold with balance escrow")
    public ResponseEntity<FormalHold> authorizeHold(@RequestBody AuthorizeHoldRequest req) {
        FormalHold hold = holdService.authorizeHold(
                req.accountId(),
                req.merchantId(),
                req.currency(),
                req.initialBalance(),
                req.amount(),
                req.ttlSeconds() != null ? req.ttlSeconds() : 86400
        );
        return ResponseEntity.ok(hold);
    }

    @PostMapping("/{id}/capture")
    @Operation(summary = "Capture an authorized or partially captured hold (partial or final)")
    public ResponseEntity<HoldTransitionVerdict> captureHold(
            @PathVariable("id") String holdId,
            @RequestBody CaptureHoldRequest req
    ) {
        HoldTransitionVerdict verdict = holdService.captureHold(
                holdId,
                req.amount(),
                req.isFinal() != null && req.isFinal()
        );
        return ResponseEntity.ok(verdict);
    }

    @PostMapping("/{id}/release")
    @Operation(summary = "Release remaining escrow back to customer available balance")
    public ResponseEntity<HoldTransitionVerdict> releaseHold(@PathVariable("id") String holdId) {
        HoldTransitionVerdict verdict = holdService.releaseHold(holdId);
        return ResponseEntity.ok(verdict);
    }

    @PostMapping("/{id}/expire")
    @Operation(summary = "Expire hold and return escrowed funds back to customer")
    public ResponseEntity<HoldTransitionVerdict> expireHold(@PathVariable("id") String holdId) {
        HoldTransitionVerdict verdict = holdService.expireHold(holdId);
        return ResponseEntity.ok(verdict);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get hold details with transition audit trails and captures")
    public ResponseEntity<HoldDetailResponse> getHold(@PathVariable("id") String holdId) {
        FormalHold hold = holdService.getHold(holdId);
        List<HoldTransitionAuditEntity> audits = holdService.getHoldAudits(holdId);
        List<HoldCaptureEntity> captures = holdService.getHoldCaptures(holdId);
        return ResponseEntity.ok(new HoldDetailResponse(hold, audits, captures));
    }

    @GetMapping
    @Operation(summary = "List all holds")
    public ResponseEntity<List<FormalHoldEntity>> getAllHolds() {
        return ResponseEntity.ok(holdService.getAllHolds());
    }

    @PostMapping("/model-check")
    @Operation(summary = "Execute TLC-style exhaustive state space model checking")
    public ResponseEntity<StateSpaceExplorationResult> runModelCheck(@RequestBody(required = false) ModelCheckRequest req) {
        int initialBalance = (req != null && req.initialBalance() != null) ? req.initialBalance() : 100;
        int maxHoldAmount = (req != null && req.maxHoldAmount() != null) ? req.maxHoldAmount() : 100;
        StateSpaceExplorationResult result = holdService.runModelCheck(initialBalance, maxHoldAmount);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/model-check/reports")
    @Operation(summary = "Retrieve history of TLA+ model checking executions")
    public ResponseEntity<List<ModelCheckReportEntity>> getModelCheckReports() {
        return ResponseEntity.ok(holdService.getModelCheckReports());
    }

    @PostMapping("/benchmark")
    @Operation(summary = "Run honest p50/p95 latency benchmarks on state transition guards")
    public ResponseEntity<HoldBenchmarkResult> runBenchmark(@RequestBody(required = false) BenchmarkRequest req) {
        int iterations = (req != null && req.iterations() != null) ? req.iterations() : 100;
        HoldBenchmarkResult result = benchmarkService.runBenchmark(iterations);
        return ResponseEntity.ok(result);
    }
}
