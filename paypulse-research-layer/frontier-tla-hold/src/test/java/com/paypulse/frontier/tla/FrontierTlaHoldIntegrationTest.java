package com.paypulse.frontier.tla;

import com.paypulse.frontier.tla.controller.HoldLifecycleController;
import com.paypulse.frontier.tla.model.FormalHold;
import com.paypulse.frontier.tla.model.HoldBenchmarkResult;
import com.paypulse.frontier.tla.model.HoldState;
import com.paypulse.frontier.tla.model.HoldTransitionVerdict;
import com.paypulse.frontier.tla.model.StateSpaceExplorationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class FrontierTlaHoldIntegrationTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    @DisplayName("Integration: Authorize hold, execute partial capture, verify balance preservation")
    void testHoldLifecycle_AuthorizeAndCaptureFlow() {
        HoldLifecycleController.AuthorizeHoldRequest authReq = new HoldLifecycleController.AuthorizeHoldRequest(
                "acc_integ_user_1",
                "merch_frontier_store",
                "USD",
                new BigDecimal("500.0000"),
                new BigDecimal("120.0000"),
                86400
        );

        ResponseEntity<FormalHold> authResp = restTemplate.postForEntity(
                "/api/v1/holds/authorize",
                authReq,
                FormalHold.class
        );

        assertEquals(HttpStatus.OK, authResp.getStatusCode());
        FormalHold createdHold = authResp.getBody();
        assertNotNull(createdHold);
        assertNotNull(createdHold.getHoldId());
        assertEquals(HoldState.AUTHORIZED, createdHold.getState());
        assertEquals(0, new BigDecimal("120.0000").compareTo(createdHold.getRemainingEscrowAmount()));

        // Capture partial amount: $45.00
        HoldLifecycleController.CaptureHoldRequest captureReq = new HoldLifecycleController.CaptureHoldRequest(
                new BigDecimal("45.0000"),
                false
        );

        ResponseEntity<HoldTransitionVerdict> captureResp = restTemplate.postForEntity(
                "/api/v1/holds/" + createdHold.getHoldId() + "/capture",
                captureReq,
                HoldTransitionVerdict.class
        );

        assertEquals(HttpStatus.OK, captureResp.getStatusCode());
        HoldTransitionVerdict verdict = captureResp.getBody();
        assertNotNull(verdict);
        assertTrue(verdict.isTransitionAllowed());
        assertTrue(verdict.isBalancePreservationProved());
        assertEquals(HoldState.PARTIALLY_CAPTURED, verdict.getNewState());

        // Fetch detail with audit trail
        ResponseEntity<HoldLifecycleController.HoldDetailResponse> detailResp = restTemplate.getForEntity(
                "/api/v1/holds/" + createdHold.getHoldId(),
                HoldLifecycleController.HoldDetailResponse.class
        );
        assertEquals(HttpStatus.OK, detailResp.getStatusCode());
        assertNotNull(detailResp.getBody());
        assertEquals(2, detailResp.getBody().audits().size()); // AUTHORIZE + CAPTURE_PARTIAL
        assertEquals(1, detailResp.getBody().captures().size());
    }

    @Test
    @DisplayName("Integration: Run state space model check endpoint")
    void testModelCheckEndpoint() {
        HoldLifecycleController.ModelCheckRequest req = new HoldLifecycleController.ModelCheckRequest(100, 100);

        ResponseEntity<StateSpaceExplorationResult> resp = restTemplate.postForEntity(
                "/api/v1/holds/model-check",
                req,
                StateSpaceExplorationResult.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        StateSpaceExplorationResult result = resp.getBody();
        assertNotNull(result);
        assertTrue(result.isProvedSafe());
        assertEquals(0, result.getInvariantViolationsCount());
        assertTrue(result.getTotalStatesExplored() > 0);
    }

    @Test
    @DisplayName("Integration: Run honest latency benchmark endpoint")
    void testBenchmarkEndpoint() {
        HoldLifecycleController.BenchmarkRequest req = new HoldLifecycleController.BenchmarkRequest(50);

        ResponseEntity<HoldBenchmarkResult> resp = restTemplate.postForEntity(
                "/api/v1/holds/benchmark",
                req,
                HoldBenchmarkResult.class
        );

        assertEquals(HttpStatus.OK, resp.getStatusCode());
        HoldBenchmarkResult bench = resp.getBody();
        assertNotNull(bench);
        assertEquals(50, bench.getTotalTransitions());
        assertTrue(bench.getP50LatencyMs() >= 0.0);
        assertTrue(bench.getP95LatencyMs() >= 0.0);
        assertNotNull(bench.getHonestyNotes());
    }
}
