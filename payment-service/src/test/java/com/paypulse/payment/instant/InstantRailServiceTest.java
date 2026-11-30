package com.paypulse.payment.instant;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InstantRailServiceTest {

    private InstantRailService instantRailService;

    @BeforeEach
    void setUp() {
        instantRailService = new InstantRailService();
        // Clear seeded records for clean test isolation
        instantRailService.clearAllBuffers();
    }

    @Test
    @DisplayName("Sub-300ms bank latency routes directly to participant bank with ACSC status")
    void testDirectBankAuthorization() {
        InstantPaymentRequest req = new InstantPaymentRequest(
            InstantRailType.FEDNOW_US,
            "alice.fednow@chase.com",
            "bob.fednow@wells.com",
            new BigDecimal("350.00"),
            "Invoice #8892 Instant FedNow Settlement",
            45 // 45ms latency << 300ms threshold
        );

        InstantPaymentResponse response = instantRailService.dispatchPayment(req);

        assertThat(response).isNotNull();
        assertThat(response.statusCode()).isEqualTo(PaymentStatusCode.ACSC);
        assertThat(response.stipMode()).isEqualTo(StipMode.DIRECT_BANK_AUTHORIZATION);
        assertThat(response.clearingReference()).startsWith("FEDNOW-CLR-");
        assertThat(response.pacs002Xml()).contains("<TxSts>ACSC</TxSts>");
        assertThat(response.pacs002Xml()).contains("<StipMode>DIRECT_BANK_AUTHORIZATION</StipMode>");
        assertThat(response.pacs002Xml()).contains("<InstdAmt Ccy=\"USD\">350.00</InstdAmt>");
        assertThat(instantRailService.getStipBuffer()).isEmpty();
    }

    @Test
    @DisplayName("Bank latency exceeding 300ms SLA triggers automatic STIP Stand-In and queues in buffer")
    void testAutomaticStipStandInOnTimeout() {
        InstantPaymentRequest req = new InstantPaymentRequest(
            InstantRailType.UPI_INDIA,
            "rohit.sharma@okaxis",
            "merchant.flipkart@upi",
            new BigDecimal("150.00"),
            "UPI 2.0 Merchant Settlement",
            450 // 450ms latency > 300ms threshold
        );

        InstantPaymentResponse response = instantRailService.dispatchPayment(req);

        assertThat(response).isNotNull();
        assertThat(response.statusCode()).isEqualTo(PaymentStatusCode.PDNG_STIP);
        assertThat(response.stipMode()).isEqualTo(StipMode.STIP_STAND_IN_ACTIVE);
        assertThat(response.clearingReference()).startsWith("UPI-STIP-");
        assertThat(response.pacs002Xml()).contains("<TxSts>PDNG_STIP</TxSts>");
        assertThat(response.pacs002Xml()).contains("<StipMode>STIP_STAND_IN_ACTIVE</StipMode>");
        assertThat(response.executionDurationMs()).isLessThan(100L); // Switch responds fast

        // Verify buffered item
        assertThat(instantRailService.getStipBuffer()).hasSize(1);
        StipBufferedItem item = instantRailService.getStipBuffer().get(0);
        assertThat(item.amountUsd()).isEqualByComparingTo("150.00");
        assertThat(item.railType()).isEqualTo(InstantRailType.UPI_INDIA);
        assertThat(item.status()).isEqualTo("QUEUED_FOR_RECONCILIATION");
        assertThat(item.reconciliationProofHash()).hasSize(64); // SHA-256
    }

    @Test
    @DisplayName("Bank simulated outage triggers STIP even with normal requested latency")
    void testSimulatedOutageForcesStip() {
        instantRailService.setSimulatedBankOutage(true);
        assertThat(instantRailService.isSimulatedBankOutage()).isTrue();

        InstantPaymentRequest req = new InstantPaymentRequest(
            InstantRailType.SEPA_INSTANT_EU,
            "hans.muller@deutschebank.de",
            "pierre.durand@bnpparibas.fr",
            new BigDecimal("820.00"),
            "Euro SEPA Instant Cross-Border",
            30 // Normally fast, but bank has outage
        );

        InstantPaymentResponse response = instantRailService.dispatchPayment(req);

        assertThat(response.stipMode()).isEqualTo(StipMode.STIP_STAND_IN_ACTIVE);
        assertThat(response.statusCode()).isEqualTo(PaymentStatusCode.PDNG_STIP);
        assertThat(instantRailService.getStipBuffer()).hasSize(1);

        instantRailService.setSimulatedBankOutage(false);
    }

    @Test
    @DisplayName("Transaction exceeding STIP single transaction limit ($5,000) is rejected during degradation")
    void testStipLimitEnforcement() {
        InstantPaymentRequest req = new InstantPaymentRequest(
            InstantRailType.FEDNOW_US,
            "corporate.treasury@goldman.com",
            "clearing.escrow@fed.gov",
            new BigDecimal("7500.00"), // Exceeds $5,000 STIP single limit
            "High value treasury movement",
            500 // degraded
        );

        InstantPaymentResponse response = instantRailService.dispatchPayment(req);

        assertThat(response.statusCode()).isEqualTo(PaymentStatusCode.RJCT);
        assertThat(response.message()).contains("exceeds STIP single transaction ceiling");
        assertThat(response.pacs002Xml()).contains("<TxSts>RJCT</TxSts>");
        // Should NOT be added to STIP buffer
        assertThat(instantRailService.getStipBuffer()).isEmpty();
    }

    @Test
    @DisplayName("Flushing STIP buffer reconciles items via camt.054 and empties queue")
    void testFlushStipBufferReconciliation() {
        // Enqueue 2 STIP items
        InstantPaymentRequest req1 = new InstantPaymentRequest(
            InstantRailType.FEDNOW_US, "user1@fed", "user2@fed", new BigDecimal("100.00"), "Tx 1", 350
        );
        InstantPaymentRequest req2 = new InstantPaymentRequest(
            InstantRailType.PIX_BRAZIL, "user1@pix", "user2@pix", new BigDecimal("250.00"), "Tx 2", 400
        );
        instantRailService.dispatchPayment(req1);
        instantRailService.dispatchPayment(req2);

        assertThat(instantRailService.getStipBuffer()).hasSize(2);

        Map<String, Object> flushResult = instantRailService.flushStipBuffer();

        assertThat(flushResult.get("status")).isEqualTo("SUCCESS");
        assertThat(flushResult.get("reconciledCount")).isEqualTo(2);
        assertThat(flushResult.get("totalVolumeUsd")).isEqualTo(new BigDecimal("350.00"));
        assertThat(flushResult.get("reconciliationBatchId").toString()).startsWith("REC-CAMT054-");

        // Pending buffer is now empty
        assertThat(instantRailService.getStipBuffer()).isEmpty();
        // Historical list has recorded the 2 items
        assertThat(instantRailService.getHistoricalReconciled()).hasSize(2);
    }

    @Test
    @DisplayName("Payment request validates positive amount and non-empty VPAs")
    void testRequestValidation() {
        assertThatThrownBy(() -> new InstantPaymentRequest(
            InstantRailType.FEDNOW_US, "", "user2@fed", new BigDecimal("100.00"), "Tx", 50
        )).isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> new InstantPaymentRequest(
            InstantRailType.FEDNOW_US, "user1@fed", "user2@fed", new BigDecimal("-10.00"), "Tx", 50
        )).isInstanceOf(IllegalArgumentException.class);
    }
}
