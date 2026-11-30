package com.paypulse.frontier.flowscore;

import com.paypulse.frontier.flowscore.controller.FlowScoreController;
import com.paypulse.frontier.flowscore.entity.FlowScoreProfileEntity;
import com.paypulse.frontier.flowscore.entity.UnderwritingAssessmentEntity;
import com.paypulse.frontier.flowscore.model.CashFlowTransaction;
import com.paypulse.frontier.flowscore.model.CreditTier;
import com.paypulse.frontier.flowscore.model.FlowScoreBenchmarkResult;
import com.paypulse.frontier.flowscore.model.FlowScoreReport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrontierFlowScoreIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Integration: Canonical seeded profiles are loaded and scored on boot")
    void testCanonicalSeededProfiles_AvailableAndScored() {
        // 1. Excellent Freelancer (Rajesh Sharma)
        ResponseEntity<FlowScoreProfileEntity> rajResp = restTemplate.getForEntity(
                "/api/v1/flowscore/profiles/user_freelancer_raj",
                FlowScoreProfileEntity.class
        );
        assertEquals(HttpStatus.OK, rajResp.getStatusCode());
        FlowScoreProfileEntity raj = rajResp.getBody();
        assertNotNull(raj);
        assertTrue(raj.getLatestFlowScore() >= 700);
        assertTrue(raj.getRecommendedCreditLimit().compareTo(BigDecimal.ZERO) > 0);

        // 2. Distressed Profile (Vikram Verma)
        ResponseEntity<FlowScoreProfileEntity> vikramResp = restTemplate.getForEntity(
                "/api/v1/flowscore/profiles/user_distressed_vikram",
                FlowScoreProfileEntity.class
        );
        assertEquals(HttpStatus.OK, vikramResp.getStatusCode());
        FlowScoreProfileEntity vikram = vikramResp.getBody();
        assertNotNull(vikram);
        assertEquals(CreditTier.POOR.name(), vikram.getLatestCreditTier());
        assertEquals(0, vikram.getRecommendedCreditLimit().compareTo(BigDecimal.ZERO));
    }

    @Test
    @DisplayName("Integration: Create profile, ingest transactions, and execute real-time underwriting")
    void testCreateProfileIngestAndUnderwrite() {
        String testUser = "user_integ_arun";

        // 1. Register Profile
        FlowScoreController.CreateProfileRequest createReq = new FlowScoreController.CreateProfileRequest(
                testUser,
                "Arun Kumar",
                "CONSULTANT"
        );
        ResponseEntity<FlowScoreProfileEntity> createResp = restTemplate.postForEntity(
                "/api/v1/flowscore/profiles",
                createReq,
                FlowScoreProfileEntity.class
        );
        assertEquals(HttpStatus.OK, createResp.getStatusCode());

        // 2. Ingest Cash Flow Stream
        Instant now = Instant.now();
        List<CashFlowTransaction> txs = List.of(
                new CashFlowTransaction("tx_a1", testUser, "INFLOW", new BigDecimal("4500.00"), "INVOICE", new BigDecimal("4500.00"), now.minus(30, ChronoUnit.DAYS)),
                new CashFlowTransaction("tx_a2", testUser, "OUTFLOW", new BigDecimal("1500.00"), "RENT", new BigDecimal("3000.00"), now.minus(25, ChronoUnit.DAYS)),
                new CashFlowTransaction("tx_a3", testUser, "INFLOW", new BigDecimal("4500.00"), "INVOICE", new BigDecimal("7500.00"), now.minus(2, ChronoUnit.DAYS))
        );

        FlowScoreController.IngestBatchRequest batchReq = new FlowScoreController.IngestBatchRequest(testUser, txs);
        ResponseEntity<Map> ingestResp = restTemplate.postForEntity(
                "/api/v1/flowscore/transactions/batch",
                batchReq,
                Map.class
        );
        assertEquals(HttpStatus.OK, ingestResp.getStatusCode());

        // 3. Trigger Underwriting
        ResponseEntity<FlowScoreReport> underwriteResp = restTemplate.postForEntity(
                "/api/v1/flowscore/underwrite/" + testUser,
                null,
                FlowScoreReport.class
        );

        assertEquals(HttpStatus.OK, underwriteResp.getStatusCode());
        FlowScoreReport report = underwriteResp.getBody();
        assertNotNull(report);
        assertEquals(testUser, report.getUserId());
        assertTrue(report.getFlowScore() >= 650);
        assertEquals("APPROVED", report.getDecision());
        assertNotNull(report.getFeatures());
        assertFalse(report.getTopAttributionFactors().isEmpty());
    }

    @Test
    @DisplayName("Integration: Retrieve latest underwriting assessment audit record")
    void testLatestAssessmentEndpoint() {
        ResponseEntity<UnderwritingAssessmentEntity> resp = restTemplate.getForEntity(
                "/api/v1/flowscore/underwrite/user_freelancer_raj/latest",
                UnderwritingAssessmentEntity.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        UnderwritingAssessmentEntity assessment = resp.getBody();
        assertNotNull(assessment);
        assertEquals("user_freelancer_raj", assessment.getUserId());
        assertNotNull(assessment.getExplainabilitySummary());
        assertTrue(assessment.getEvaluationLatencyMs() >= 0.0);
    }

    @Test
    @DisplayName("Integration: Benchmark endpoint returns honest streaming feature extraction and scoring stats")
    void testBenchmarkEndpoint() {
        FlowScoreController.BenchmarkRequest req = new FlowScoreController.BenchmarkRequest(20);

        ResponseEntity<FlowScoreBenchmarkResult> resp = restTemplate.postForEntity(
                "/api/v1/flowscore/benchmark",
                req,
                FlowScoreBenchmarkResult.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        FlowScoreBenchmarkResult bench = resp.getBody();
        assertNotNull(bench);
        assertEquals(20, bench.getTotalProfilesEvaluated());
        assertEquals(600, bench.getTotalTransactionsProcessed()); // 20 * 30
        assertTrue(bench.getP50LatencyMs() >= 0.0);
        assertTrue(bench.getP95LatencyMs() >= 0.0);
        assertNotNull(bench.getHonestyNotes());
    }
}
