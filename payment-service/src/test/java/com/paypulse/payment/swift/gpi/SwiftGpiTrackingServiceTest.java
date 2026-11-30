package com.paypulse.payment.swift.gpi;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SwiftGpiTrackingServiceTest {

    private SwiftGpiTrackingService gpiService;

    @BeforeEach
    void setUp() {
        gpiService = new SwiftGpiTrackingService();
    }

    @Test
    @DisplayName("Initiated SWIFT gpi payment generates RFC 4122 UUID v4 compliant UETR")
    void testUetrFollowsRfc4122UuidV4Format() {
        GpiPaymentInitiationRequest req = new GpiPaymentInitiationRequest(
            "Morgan Stanley Prime Treasury",
            "US44MSNY001234567890",
            "MSNYUS33",
            "Rolls-Royce Holdings PLC",
            "GB29BARC20000087654321",
            "BARCGB22",
            new BigDecimal("1500000.00"),
            "USD",
            GpiServiceLevel.G001_STANDARD_GPI
        );

        GpiTransactionRecord tx = gpiService.initiateGpiPayment(req);

        assertNotNull(tx);
        assertNotNull(tx.uetr());
        // RFC 4122 UUID v4 regex validation
        assertTrue(tx.uetr().matches("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$"),
            "UETR must conform strictly to RFC 4122 UUID Version 4 specification: " + tx.uetr());
    }

    @Test
    @DisplayName("Cross-border payment traverses 4 correspondent banking hops ending in ACSC settlement completion")
    void testMultiHopCorrespondentProgressionToAcsc() {
        GpiPaymentInitiationRequest req = new GpiPaymentInitiationRequest(
            "Apple Treasury Corp",
            "US12CHAS33998877665544",
            "CHASUS33",
            "ASML Holding NV",
            "NL91ABNA0417164300",
            "ABNANL2A",
            new BigDecimal("850000.00"),
            "USD",
            GpiServiceLevel.G001_STANDARD_GPI
        );

        GpiTransactionRecord tx = gpiService.initiateGpiPayment(req);

        assertNotNull(tx);
        assertEquals(GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED, tx.currentStatus());

        List<GpiCorrespondentHop> hops = tx.hops();
        assertEquals(4, hops.size(), "Should have exactly 4 correspondent hops");

        assertEquals(GpiPaymentStatus.ACCP_INITIATED, hops.get(0).hopStatus());
        assertEquals(GpiPaymentStatus.ACSP_IN_TRANSIT, hops.get(1).hopStatus());
        assertEquals(GpiPaymentStatus.ACSP_IN_TRANSIT, hops.get(2).hopStatus());
        assertEquals(GpiPaymentStatus.ACSC_SETTLEMENT_COMPLETED, hops.get(3).hopStatus());
    }

    @Test
    @DisplayName("Fee conservation invariant holds: Gross Instructed Amount == Settled Amount + Total Deductions")
    void testMathematicalFeeConservationInvariant() {
        GpiPaymentInitiationRequest req = new GpiPaymentInitiationRequest(
            "Tesla Inc Treasury",
            "US55CITI33112233445566",
            "CITIUS33",
            "Infineon Technologies AG",
            "DE89DBBE001234567890",
            "DEUTDEDD",
            new BigDecimal("645000.00"),
            "USD",
            GpiServiceLevel.G001_STANDARD_GPI
        );

        GpiTransactionRecord tx = gpiService.initiateGpiPayment(req);

        BigDecimal sum = tx.settledAmount().add(tx.totalDeductions());
        assertEquals(0, tx.instructedAmount().compareTo(sum),
            "Fee Conservation Invariant Violated: Instructed " + tx.instructedAmount() + " != Settled + Deductions " + sum);
        assertEquals(0, tx.totalDeductions().compareTo(new BigDecimal("25.00"))); // $15 + $10
    }

    @Test
    @DisplayName("Generates valid ISO 20022 pacs.002.001.10 Payment Status Report XML containing UETR")
    void testPacs002XmlReportStructure() {
        GpiTransactionRecord tx = gpiService.getAllTransactions().get(0);
        String xml = tx.pacs002XmlReport();

        assertNotNull(xml);
        assertTrue(xml.contains("<Document xmlns=\"urn:iso:std:iso:20022:tech:xsd:pacs.002.001.10\">"));
        assertTrue(xml.contains("<OrgnlUETR>" + tx.uetr() + "</OrgnlUETR>"));
        assertTrue(xml.contains("<TxSts>ACSC</TxSts>"));
        assertTrue(xml.contains("<InstgAgt>"));
        assertTrue(xml.contains("<InstdAgt>"));
    }

    @Test
    @DisplayName("SWIFT gpi real-time routing SLA achieves sub-second simulated settlement")
    void testTotalTransitLatencyUnderGpiSla() {
        GpiPaymentInitiationRequest req = new GpiPaymentInitiationRequest(
            "Stripe Payments UK",
            "GB00BARC20000012345678",
            "BARCGB22",
            "Adyen NV Amsterdam",
            "NL02INGB0001234567",
            "INGBNL2A",
            new BigDecimal("120000.00"),
            "USD",
            GpiServiceLevel.G002_INSTANT_GPI
        );

        GpiTransactionRecord tx = gpiService.initiateGpiPayment(req);

        assertTrue(tx.totalTransitDurationMs() > 0);
        assertTrue(tx.totalTransitDurationMs() < 1000, "SWIFT gpi transit duration must be sub-second in simulated engine");
    }
}
