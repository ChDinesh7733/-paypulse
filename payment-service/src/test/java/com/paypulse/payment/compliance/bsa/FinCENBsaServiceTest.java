package com.paypulse.payment.compliance.bsa;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class FinCENBsaServiceTest {

    private FinCENBsaService bsaService;

    @BeforeEach
    void setUp() {
        bsaService = new FinCENBsaService();
        bsaService.init();
    }

    @Test
    @DisplayName("Verify Initial FinCEN Regulatory Reports Loaded with XML and Signatures")
    void testInitialRegulatoryReportsLoaded() {
        List<BsaReport> reports = bsaService.getAllReports();
        assertEquals(3, reports.size(), "Should load 3 default institutional BSA filings");

        for (BsaReport r : reports) {
            assertNotNull(r.getReportId());
            assertNotNull(r.getSubject());
            assertNotNull(r.getXmlPayload());
            assertNotNull(r.getSha256DigitalSignature());
            assertNotNull(r.getAiNarrative());
            assertEquals(BsaFilingStatus.PACKAGED_XML, r.getFilingStatus());
        }
    }

    @Test
    @DisplayName("Verify CTR Form 112: 24-Hour Aggregation Rule Breach (31 CFR 1010.313 > $10,000)")
    void testCtr24HourAggregationRule() {
        BsaReport ctr = bsaService.getReportById("BSA-CTR-2026-002")
                .orElseThrow(() -> new AssertionError("CTR Report BSA-CTR-2026-002 not found"));

        assertEquals(BsaReportType.CTR_FORM_112, ctr.getReportType());
        assertEquals("CTRX", ctr.getReportType().getXmlFormCode());
        assertEquals("31 CFR 1010.311", ctr.getReportType().getRegulationCfr());

        // Verify aggregation rule: 3 transactions totaling $14,500 (> $10k)
        assertEquals(3, ctr.getTransactions().size());
        assertEquals(0, BigDecimal.valueOf(14500.00).compareTo(ctr.getAggregatedAmountUsd()));
        assertTrue(ctr.getAggregatedAmountUsd().compareTo(BigDecimal.valueOf(10000.00)) > 0,
                "Aggregated currency must exceed $10,000 threshold to mandate CTR filing");
    }

    @Test
    @DisplayName("Verify SAR Form 111: Rapid Structuring Detection & 5-Factor AI Narrative Synthesis")
    void testSarStructuringDetectionAndAiNarrative() {
        BsaReport sar = bsaService.getReportById("BSA-SAR-2026-001")
                .orElseThrow(() -> new AssertionError("SAR Report BSA-SAR-2026-001 not found"));

        assertEquals(BsaReportType.SAR_FORM_111, sar.getReportType());
        assertEquals("SARX", sar.getReportType().getXmlFormCode());

        // Verify structuring: 4 transactions below $5,000 threshold totaling $19,620
        assertEquals(4, sar.getTransactions().size());
        assertEquals(0, BigDecimal.valueOf(19620.00).compareTo(sar.getAggregatedAmountUsd()));

        for (BsaTransaction tx : sar.getTransactions()) {
            assertTrue(tx.amountUsd().compareTo(BigDecimal.valueOf(5000.00)) < 0,
                    "Each structured transaction should be under the $5,000 standard reporting trigger");
        }

        // Verify 5 Essential Elements of FinCEN Part V Narrative
        String narrative = sar.getAiNarrative();
        assertNotNull(narrative);
        assertTrue(narrative.contains("1. WHO:"), "Must address WHO (Subject identity)");
        assertTrue(narrative.contains("2. WHAT:"), "Must address WHAT (Financial aggregation)");
        assertTrue(narrative.contains("3. WHEN:"), "Must address WHEN (Chronological interval)");
        assertTrue(narrative.contains("4. WHERE:"), "Must address WHERE (Clearing ingress and egress)");
        assertTrue(narrative.contains("5. WHY"), "Must address WHY (Investigative structuring synthesis)");
    }

    @Test
    @DisplayName("Verify Canonical FinCEN XML Schema and SHA-256 Digital Signature Stamp")
    void testFinCENXmlBatchSchemaAndSha256Signature() {
        BsaReport sar = bsaService.getReportById("BSA-SAR-2026-001").orElseThrow();
        String xml = sar.getXmlPayload();

        assertTrue(xml.startsWith("<?xml version=\"1.0\" encoding=\"UTF-8\"?>"));
        assertTrue(xml.contains("<EFilingBatchXML xmlns=\"http://www.fincen.gov/bsa\" FormTypeCode=\"SARX\">"));
        assertTrue(xml.contains("<BatchHeader>"));
        assertTrue(xml.contains("<TransmitterLegalName>PAYPULSE FINANCIAL TECHNOLOGIES LLC</TransmitterLegalName>"));
        assertTrue(xml.contains("<Activity SeqNum=\"1\">"));
        assertTrue(xml.contains("<SubjectParty>"));
        assertTrue(xml.contains("<PartV_NarrativeText>"));
        assertTrue(xml.contains("<ElectronicSignature>"));
        assertTrue(xml.contains("<DigestMethod>http://www.w3.org/2001/04/xmlenc#sha256</DigestMethod>"));

        String signature = sar.getSha256DigitalSignature();
        assertNotNull(signature);
        assertEquals(64, signature.length(), "SHA-256 signature must be 64 hexadecimal characters");
        assertTrue(signature.matches("^[a-f0-9]{64}$"), "SHA-256 signature must match hex format");
    }

    @Test
    @DisplayName("Verify Electronic Batch Transmission to FinCEN Gateway and BSA_ACK Issuance")
    void testElectronicTransmissionAndBsaAckIssuance() {
        Map<String, Object> ack = bsaService.transmitToFinCen("BSA-SAR-2026-001");

        assertNotNull(ack);
        assertEquals("BSA-SAR-2026-001", ack.get("reportId"));
        assertEquals("ACCEPTED", ack.get("filingStatus"));
        assertEquals("SARX", ack.get("formTypeCode"));
        assertNotNull(ack.get("acceptanceTimestamp"));

        String trackingId = (String) ack.get("trackingId");
        assertNotNull(trackingId);
        assertTrue(trackingId.startsWith("BSA-ACK-"), "Tracking ID must have official BSA-ACK prefix");

        // Verify status transition
        BsaReport report = bsaService.getReportById("BSA-SAR-2026-001").orElseThrow();
        assertEquals(BsaFilingStatus.ACCEPTED, report.getFilingStatus());
        assertEquals(trackingId, report.getTrackingId());
    }

    @Test
    @DisplayName("Verify Real-Time Dynamic Anomaly Detection Simulation")
    void testSimulateDetection() {
        BsaReport dynReport = bsaService.simulateDetection("Quantum Hedge Fund Ltd", "CTR", 7200.00, 6800.00);

        assertNotNull(dynReport);
        assertTrue(dynReport.getReportId().startsWith("BSA-CTR-"));
        assertEquals(BsaReportType.CTR_FORM_112, dynReport.getReportType());
        assertEquals(0, BigDecimal.valueOf(14000.00).compareTo(dynReport.getAggregatedAmountUsd()));
        assertNotNull(dynReport.getXmlPayload());
        assertNotNull(dynReport.getSha256DigitalSignature());
    }
}
