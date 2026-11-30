package com.paypulse.payment.carbon;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase 44: Green FinTech Carbon Offset Clearinghouse & Scope 1-3 ESG Settlement Engine Tests")
class CarbonOffsetClearingServiceTest {

    private CarbonOffsetClearingService service;

    @BeforeEach
    void setUp() {
        service = new CarbonOffsetClearingService();
        service.init();
    }

    @Test
    @DisplayName("1. Verify baseline carbon project registry seeding and inventory")
    void testInitialProjectInventorySeeding() {
        Collection<CarbonProjectBatch> projects = service.getProjects();
        assertEquals(4, projects.size());

        CarbonProjectBatch dac = service.getProject("PRJ-DAC-001");
        assertNotNull(dac);
        assertEquals(CarbonRegistryType.VERRA_VCS, dac.registry());
        assertEquals(CarbonProjectType.DIRECT_AIR_CAPTURE, dac.projectType());
        assertEquals(new BigDecimal("25000.000000"), dac.availableTonnes());
        assertEquals(new BigDecimal("1240.000000"), dac.retiredTonnes());
        assertEquals(new BigDecimal("48.50"), dac.pricePerTonneUsd());
        assertEquals(1000, dac.permanenceYears());
    }

    @Test
    @DisplayName("2. Test Scope 3 Value Chain emission estimation for commercial flight (MCC 3000)")
    void testMccEmissionEstimatesAirlinesScope3() {
        // $1,000 spend at Airline MCC 3000 (450 g / $) -> 450,000 g -> 0.450000 t
        EstimateEmissionsRequest req = new EstimateEmissionsRequest("TX-FLIGHT-01", new BigDecimal("1000.00"), "3000");
        TransactionEmissionEstimate est = service.estimateEmissions(req);

        assertEquals("TX-FLIGHT-01", est.transactionId());
        assertEquals(GhgScopeType.SCOPE_3_VALUE_CHAIN, est.ghgScope());
        assertEquals(new BigDecimal("450000.00"), est.carbonGrams());
        assertEquals(new BigDecimal("0.450000"), est.carbonTonnes());
        // 0.45 tonnes * $22.00 benchmark = $9.90
        assertEquals(new BigDecimal("9.90"), est.offsetCostUsd());
    }

    @Test
    @DisplayName("3. Test Scope 1 Direct combustion emission estimation for automotive fuel (MCC 5541)")
    void testMccEmissionEstimatesFuelScope1() {
        // $500 spend at Fuel MCC 5541 (820 g / $) -> 410,000 g -> 0.410000 t
        EstimateEmissionsRequest req = new EstimateEmissionsRequest("TX-FUEL-02", new BigDecimal("500.00"), "5541");
        TransactionEmissionEstimate est = service.estimateEmissions(req);

        assertEquals(GhgScopeType.SCOPE_1_DIRECT, est.ghgScope());
        assertEquals(new BigDecimal("410000.00"), est.carbonGrams());
        assertEquals(new BigDecimal("0.410000"), est.carbonTonnes());
        // 0.41 * $22.00 = $9.02
        assertEquals(new BigDecimal("9.02"), est.offsetCostUsd());
    }

    @Test
    @DisplayName("4. Test Scope 2 Indirect energy emission estimation for cloud compute (MCC 7372)")
    void testMccEmissionEstimatesCloudScope2() {
        // $2,000 spend at Cloud MCC 7372 (85 g / $) -> 170,000 g -> 0.170000 t
        EstimateEmissionsRequest req = new EstimateEmissionsRequest("TX-CLOUD-03", new BigDecimal("2000.00"), "7372");
        TransactionEmissionEstimate est = service.estimateEmissions(req);

        assertEquals(GhgScopeType.SCOPE_2_INDIRECT_ENERGY, est.ghgScope());
        assertEquals(new BigDecimal("170000.00"), est.carbonGrams());
        assertEquals(new BigDecimal("0.170000"), est.carbonTonnes());
        // 0.17 * $22.00 = $3.74
        assertEquals(new BigDecimal("3.74"), est.offsetCostUsd());
    }

    @Test
    @DisplayName("5. Test verified credit retirement, serial number burn, and certificate generation")
    void testCreditRetirementAndSerialBurn() {
        BigDecimal tonnes = new BigDecimal("10.500000");
        RetireCreditsRequest req = new RetireCreditsRequest(
                "TX-SETTLE-001",
                "MERCHANT-AMAZON-EU",
                "PRJ-MNG-002",
                tonnes
        );

        CarbonRetirementCertificate cert = service.retireCredits(req);

        assertNotNull(cert);
        assertTrue(cert.certificateId().startsWith("CERT-ESG-"));
        assertEquals("PRJ-MNG-002", cert.projectId());
        assertEquals(CarbonRegistryType.GOLD_STANDARD, cert.registry());
        assertTrue(cert.serialNumber().startsWith("GS-2026-BD-PAYPULSE-"));
        assertEquals(tonnes, cert.tonnesRetired());
        // 10.5 tonnes * $22.00 = $231.00
        assertEquals(new BigDecimal("231.00"), cert.costUsd());
        assertNotNull(cert.merkleRootHash());
        assertNotNull(cert.sha256CertificateFingerprint());

        // Verify project inventory was updated
        CarbonProjectBatch updated = service.getProject("PRJ-MNG-002");
        assertEquals(new BigDecimal("74989.500000"), updated.availableTonnes());
        assertEquals(new BigDecimal("8510.500000"), updated.retiredTonnes());
    }

    @Test
    @DisplayName("6. Test cryptographic Merkle tree computation, proof path, and public verification")
    void testMerkleInclusionProofAndVerification() {
        // Retire 3 batches to populate a multi-leaf binary tree
        CarbonRetirementCertificate cert1 = service.retireCredits(new RetireCreditsRequest(
                "TX-1", "MERCHANT-A", "PRJ-DAC-001", new BigDecimal("2.000000")));
        CarbonRetirementCertificate cert2 = service.retireCredits(new RetireCreditsRequest(
                "TX-2", "MERCHANT-B", "PRJ-MNG-002", new BigDecimal("5.000000")));
        CarbonRetirementCertificate cert3 = service.retireCredits(new RetireCreditsRequest(
                "TX-3", "MERCHANT-C", "PRJ-BIO-003", new BigDecimal("1.500000")));

        // Verify Cert 1
        CarbonVerificationResult res1 = service.verifyCertificate(cert1.certificateId());
        assertTrue(res1.valid(), "Cert 1 Merkle proof should verify successfully");
        assertEquals(cert1.certificateId(), res1.certificateId());
        assertEquals(cert1.merkleRootHash(), res1.merkleRootHash());

        // Verify Cert 2
        CarbonVerificationResult res2 = service.verifyCertificate(cert2.certificateId());
        assertTrue(res2.valid(), "Cert 2 Merkle proof should verify successfully");
        assertEquals(cert2.certificateId(), res2.certificateId());

        // Verify Cert 3
        CarbonVerificationResult res3 = service.verifyCertificate(cert3.certificateId());
        assertTrue(res3.valid(), "Cert 3 Merkle proof should verify successfully");
        assertEquals(cert3.certificateId(), res3.certificateId());

        // Verify clearinghouse stats
        Map<String, Object> stats = service.getClearinghouseStats();
        assertEquals(new BigDecimal("8.5000"), stats.get("totalNeutralizedTonnes"));
        assertEquals(3, stats.get("totalCertificatesMinted"));
    }

    @Test
    @DisplayName("7. Reject retirement exceeding available project credit inventory")
    void testInsufficientCarbonCreditInventoryThrows() {
        RetireCreditsRequest req = new RetireCreditsRequest(
                "TX-EXCESS",
                "MERCHANT-GREEDY",
                "PRJ-DAC-001",
                new BigDecimal("999999.000000") // Exceeds 25,000 tonnes available
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.retireCredits(req));
        assertTrue(ex.getMessage().contains("Insufficient available carbon credit inventory"));
    }

    @Test
    @DisplayName("8. Reject non-positive retirement quantity")
    void testZeroOrNegativeRetirementThrows() {
        RetireCreditsRequest reqZero = new RetireCreditsRequest(
                "TX-ZERO", "MERCHANT-X", "PRJ-DAC-001", BigDecimal.ZERO);
        assertThrows(IllegalArgumentException.class, () -> service.retireCredits(reqZero));

        RetireCreditsRequest reqNeg = new RetireCreditsRequest(
                "TX-NEG", "MERCHANT-X", "PRJ-DAC-001", new BigDecimal("-5.00"));
        assertThrows(IllegalArgumentException.class, () -> service.retireCredits(reqNeg));
    }
}
