package com.paypulse.payment.tax;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ContinuousTaxClearingServiceTest {

    private ContinuousTaxClearingService taxService;

    @BeforeEach
    void setUp() {
        taxService = new ContinuousTaxClearingService();
    }

    @Test
    @DisplayName("Verified Form W-9 merchant incurs 0% federal backup withholding")
    void testVerifiedW9ZeroWithholding() {
        TaxCalculationRequest req = new TaxCalculationRequest(
            "mer_stripe_tech_01",
            new BigDecimal("10000.00"),
            "USD",
            new BigDecimal("150.00")
        );

        TaxWithholdingResult res = taxService.calculateAndClearTax(req);

        assertNotNull(res);
        assertEquals("mer_stripe_tech_01", res.merchantId());
        assertEquals(0, res.withholdingRatePercent().compareTo(BigDecimal.ZERO));
        assertEquals(0, res.taxWithheld().compareTo(BigDecimal.ZERO));
        assertEquals(0, res.netDisbursed().compareTo(new BigDecimal("9850.00")));
        assertFalse(res.backupWithholdingApplied());
        assertEquals("tax:escrow:irs:backup_withholding_3406:2026", res.escrowSubLedgerAccount());
    }

    @Test
    @DisplayName("IRS CP2100 B-Notice mismatch triggers mandatory 24% IRC § 3406 backup withholding")
    void testBNoticeMismatchMandates24PercentBackupWithholding() {
        TaxCalculationRequest req = new TaxCalculationRequest(
            "mer_marketplace_03",
            new BigDecimal("1000.00"),
            "USD",
            BigDecimal.ZERO
        );

        TaxWithholdingResult res = taxService.calculateAndClearTax(req);

        assertNotNull(res);
        assertEquals(0, res.withholdingRatePercent().compareTo(new BigDecimal("24.00")));
        assertEquals(0, res.taxWithheld().compareTo(new BigDecimal("240.00")));
        assertEquals(0, res.netDisbursed().compareTo(new BigDecimal("760.00")));
        assertTrue(res.backupWithholdingApplied());
        assertEquals(res.grossAmount(), res.netDisbursed().add(res.taxWithheld()).add(res.platformFee()));
    }

    @Test
    @DisplayName("India Section 194-O deducts statutory 1.0% TDS to CBIC escrow")
    void testIndiaSection194OTdsCalculation() {
        TaxCalculationRequest req = new TaxCalculationRequest(
            "mer_gig_creator_02",
            new BigDecimal("50000.00"),
            "INR",
            new BigDecimal("500.00")
        );

        TaxWithholdingResult res = taxService.calculateAndClearTax(req);

        assertNotNull(res);
        assertEquals(0, res.withholdingRatePercent().compareTo(new BigDecimal("1.00")));
        assertEquals(0, res.taxWithheld().compareTo(new BigDecimal("500.00"))); // 1% of 50,000 = 500
        assertEquals(0, res.netDisbursed().compareTo(new BigDecimal("49000.00"))); // 50,000 - 500 - 500 = 49,000
        assertEquals("tax:escrow:cbic:tds_194o:2026", res.escrowSubLedgerAccount());
        assertFalse(res.backupWithholdingApplied());
    }

    @Test
    @DisplayName("Mathematical zero-drift invariant holds across fractional amounts: Gross == Net + Tax + Fee")
    void testMathematicalZeroDriftInvariant() {
        // Transition merchant to B-Notice
        taxService.updateTinVerificationStatus("mer_dev_seller_04", TinVerificationStatus.B_NOTICE_MISMATCH);

        TaxCalculationRequest req = new TaxCalculationRequest(
            "mer_dev_seller_04",
            new BigDecimal("3456.78"),
            "USD",
            new BigDecimal("12.34")
        );

        TaxWithholdingResult res = taxService.calculateAndClearTax(req);

        BigDecimal sum = res.netDisbursed().add(res.taxWithheld()).add(res.platformFee());
        assertEquals(0, res.grossAmount().compareTo(sum), "Gross amount must exactly equal Net + Tax + Platform Fee");
    }

    @Test
    @DisplayName("IRS Publication 1220 Batch generation produces exact 750-character records with SHA-256 manifest")
    void testIrsPublication1220BatchGenerationAndChecksum() {
        TaxBatchFilingRecord batch = taxService.generateIrsPublication1220Batch(2026);

        assertNotNull(batch);
        assertEquals(2026, batch.taxYear());
        assertTrue(batch.totalPayeesCount() >= 3);
        assertNotNull(batch.sha256BatchChecksum());
        assertEquals(64, batch.sha256BatchChecksum().length());

        String[] lines = batch.publication1220BatchText().split("\n");
        assertTrue(lines.length >= 5); // Rec A, at least 3 Rec B's, Rec C, Rec F

        for (String line : lines) {
            assertEquals(750, line.length(), "Each IRS Publication 1220 magnetic tape record must be exactly 750 characters");
        }

        assertTrue(lines[0].startsWith("A2026K123456789"));
        assertTrue(lines[lines.length - 2].startsWith("C"));
        assertTrue(lines[lines.length - 1].startsWith("F"));
    }
}
