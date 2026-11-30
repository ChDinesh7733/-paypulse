package com.paypulse.payment.dispute.scheme;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SchemeDisputeServiceTest {

    private SchemeDisputeService disputeService;
    private CompellingEvidenceEngine compellingEvidenceEngine;

    @BeforeEach
    void setUp() {
        compellingEvidenceEngine = new CompellingEvidenceEngine();
        disputeService = new SchemeDisputeService(compellingEvidenceEngine);
        disputeService.init();
    }

    @Test
    @DisplayName("Verify Initial Scheme Dispute Cases Loaded with Escrow Allocation")
    void testInitialCasesLoaded() {
        List<DisputeCase> cases = disputeService.getAllCases();
        assertEquals(3, cases.size(), "Should load 3 initial institutional dispute cases");

        for (DisputeCase c : cases) {
            assertNotNull(c.getDisputeId());
            assertNotNull(c.getChargeId());
            assertNotNull(c.getSchemeNetwork());
            assertNotNull(c.getReasonCode());
            assertNotNull(c.getDisputedAmountUsd());
            assertEquals(0, BigDecimal.valueOf(15.00).compareTo(c.getSchemeFeeUsd()));
            assertNotNull(c.getLedgerEscrowTransferId(), "Dispute must hold funds in Dispute Escrow account");
            assertNotNull(c.getHistory());
            assertFalse(c.getHistory().isEmpty());
        }
    }

    @Test
    @DisplayName("Verify Visa CE 3.0 Qualification: 2 prior undisputed txs with matching IP and Device")
    void testCompellingEvidence30Qualification() {
        DisputeCase case1 = disputeService.getCaseById("DSP-VISA-2026-001")
                .orElseThrow(() -> new AssertionError("DSP-VISA-2026-001 not found"));

        assertEquals(DisputeReasonCode.VISA_10_4_FRAUD_CARD_ABSENT, case1.getReasonCode());
        assertTrue(case1.getReasonCode().isCe30Eligible());

        CompellingEvidenceEngine.EvaluationResult result = disputeService.evaluateCe30("DSP-VISA-2026-001");

        assertTrue(result.qualified(), "Should qualify under Visa CE 3.0 rules");
        assertTrue(result.matchScore() >= 80, "Match score should be >= 80%");
        assertTrue(result.matchedElements().contains("IP_ADDRESS"), "Must match IP address");
        assertTrue(result.matchedElements().contains("DEVICE_FINGERPRINT"), "Must match Device Fingerprint");
        assertTrue(case1.isCe30Eligible());
    }

    @Test
    @DisplayName("Verify Commercial Dispute Disqualification from CE 3.0 (Visa 13.1 Merchandise Not Received)")
    void testNonEligibleDisputeDisqualification() {
        DisputeCase case3 = disputeService.getCaseById("DSP-VISA-2026-003")
                .orElseThrow(() -> new AssertionError("DSP-VISA-2026-003 not found"));

        assertEquals(DisputeReasonCode.VISA_13_1_MERCHANDISE_NOT_RECEIVED, case3.getReasonCode());
        assertFalse(case3.getReasonCode().isCe30Eligible(), "Visa 13.1 is commercial dispute, ineligible for CE 3.0");

        CompellingEvidenceEngine.EvaluationResult result = disputeService.evaluateCe30("DSP-VISA-2026-003");

        assertFalse(result.qualified());
        assertEquals(0, result.matchScore());
    }

    @Test
    @DisplayName("Verify Representment Evidence Submission to Card Scheme")
    void testRepresentmentSubmission() {
        DisputeCase case1 = disputeService.submitRepresentment("DSP-VISA-2026-001", "Carrier Proof of Delivery + CE 3.0 Match");

        assertEquals(DisputeStage.REPRESENTMENT_SUBMITTED, case1.getCurrentStage());
        assertNotNull(case1.getRepresentmentPacketSummary());
        assertTrue(case1.getHistory().stream().anyMatch(h -> h.contains("Representment packet dispatched")));
    }

    @Test
    @DisplayName("Verify Scheme Arbitration Committee Ruling and Escrow Reversal on Merchant Win")
    void testSchemeArbitrationVerdictAndEscrowSettlement() {
        // Evaluate and simulate win under CE 3.0
        DisputeCase resolved = disputeService.simulateArbitrationVerdict("DSP-VISA-2026-001", true);

        assertEquals(DisputeStage.RESOLVED_MERCHANT_WON, resolved.getCurrentStage());
        assertEquals("MERCHANT_WON", resolved.getVerdict());
        assertTrue(resolved.getHistory().stream().anyMatch(h -> h.contains("Ruling: WON")));
    }

    @Test
    @DisplayName("Verify Dynamic Incoming Dispute Simulation with Escrow Reservation")
    void testSimulateIncomingDispute() {
        DisputeCase incoming = disputeService.simulateIncomingDispute("Ford Prefect", "VISA", "10.4", 950.00);

        assertNotNull(incoming);
        assertTrue(incoming.getDisputeId().startsWith("DSP-VISA-"));
        assertEquals(0, BigDecimal.valueOf(950.00).compareTo(incoming.getDisputedAmountUsd()));
        assertNotNull(incoming.getLedgerEscrowTransferId());
        assertTrue(incoming.isCe30Eligible());
    }
}
