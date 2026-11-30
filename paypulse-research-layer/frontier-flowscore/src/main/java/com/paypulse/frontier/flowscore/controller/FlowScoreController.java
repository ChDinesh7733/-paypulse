package com.paypulse.frontier.flowscore.controller;

import com.paypulse.frontier.flowscore.entity.FlowScoreProfileEntity;
import com.paypulse.frontier.flowscore.entity.UnderwritingAssessmentEntity;
import com.paypulse.frontier.flowscore.model.CashFlowTransaction;
import com.paypulse.frontier.flowscore.model.FlowScoreBenchmarkResult;
import com.paypulse.frontier.flowscore.model.FlowScoreReport;
import com.paypulse.frontier.flowscore.service.FlowScoreBenchmarkService;
import com.paypulse.frontier.flowscore.service.FlowScoreService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/flowscore")
@RequiredArgsConstructor
@Tag(name = "FlowScore Alternative Underwriting", description = "Real-time Cash Flow Underwriting, Inflow Regularity, and Credit Scoring")
public class FlowScoreController {

    private final FlowScoreService flowScoreService;
    private final FlowScoreBenchmarkService benchmarkService;

    public record CreateProfileRequest(
            String userId,
            String userName,
            String employmentType
    ) {}

    public record IngestBatchRequest(
            String userId,
            List<CashFlowTransaction> transactions
    ) {}

    public record BenchmarkRequest(
            Integer iterations
    ) {}

    @PostMapping("/profiles")
    @Operation(summary = "Register applicant profile")
    public ResponseEntity<FlowScoreProfileEntity> createProfile(@RequestBody CreateProfileRequest req) {
        FlowScoreProfileEntity profile = flowScoreService.createProfile(req.userId(), req.userName(), req.employmentType());
        return ResponseEntity.ok(profile);
    }

    @PostMapping("/transactions/batch")
    @Operation(summary = "Ingest a batch of cash-flow transactions for an applicant")
    public ResponseEntity<Map<String, Object>> ingestBatch(@RequestBody IngestBatchRequest req) {
        flowScoreService.ingestTransactions(req.userId(), req.transactions());
        return ResponseEntity.ok(Map.of(
                "status", "INGESTED",
                "userId", req.userId(),
                "count", req.transactions() != null ? req.transactions().size() : 0
        ));
    }

    @PostMapping("/underwrite/{userId}")
    @Operation(summary = "Execute real-time cash flow underwriting and calculate FlowScore (300-850)")
    public ResponseEntity<FlowScoreReport> underwriteUser(@PathVariable("userId") String userId) {
        FlowScoreReport report = flowScoreService.underwriteUser(userId);
        return ResponseEntity.ok(report);
    }

    @GetMapping("/underwrite/{userId}/latest")
    @Operation(summary = "Retrieve latest underwriting assessment and regulatory explainability factors")
    public ResponseEntity<UnderwritingAssessmentEntity> getLatestAssessment(@PathVariable("userId") String userId) {
        return ResponseEntity.ok(flowScoreService.getLatestAssessment(userId));
    }

    @GetMapping("/profiles/{userId}")
    @Operation(summary = "Retrieve applicant profile snapshot")
    public ResponseEntity<FlowScoreProfileEntity> getProfile(@PathVariable("userId") String userId) {
        return ResponseEntity.ok(flowScoreService.getProfile(userId));
    }

    @GetMapping("/profiles")
    @Operation(summary = "List all applicant profiles")
    public ResponseEntity<List<FlowScoreProfileEntity>> getAllProfiles() {
        return ResponseEntity.ok(flowScoreService.getAllProfiles());
    }

    @PostMapping("/benchmark")
    @Operation(summary = "Run empirical latency benchmark for streaming feature extraction and scoring")
    public ResponseEntity<FlowScoreBenchmarkResult> runBenchmark(@RequestBody(required = false) BenchmarkRequest req) {
        int iter = req != null && req.iterations() != null ? req.iterations() : 50;
        return ResponseEntity.ok(benchmarkService.runBenchmark(iter));
    }
}
