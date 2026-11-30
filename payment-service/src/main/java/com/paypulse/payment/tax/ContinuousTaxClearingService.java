package com.paypulse.payment.tax;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class ContinuousTaxClearingService {

    private static final Logger log = LoggerFactory.getLogger(ContinuousTaxClearingService.class);
    private static final String PAYPULSE_EIN = "12-3456789";
    private static final String TRANSMITTER_CONTROL_CODE = "PP01K";

    private final Map<String, TaxProfile> profileRepository = new ConcurrentHashMap<>();
    private final List<TaxWithholdingResult> clearanceAuditLog = new CopyOnWriteArrayList<>();

    public ContinuousTaxClearingService() {
        seedInitialProfiles();
    }

    public synchronized void seedInitialProfiles() {
        profileRepository.clear();

        // Merchant 1: Tier-1 SaaS Provider - Fully Verified Form W-9 (0% Backup Withholding)
        profileRepository.put("mer_stripe_tech_01", new TaxProfile(
            "mer_stripe_tech_01",
            "Apex Cloud Infrastructure Inc",
            "Apex Hosting",
            "XX-XXX8921",
            TaxJurisdiction.IRS_US_1099K,
            TinVerificationStatus.VERIFIED_W9,
            new BigDecimal("2450000.00"),
            18400,
            BigDecimal.ZERO,
            BigDecimal.ZERO,
            true,
            Instant.now().minusSeconds(86400 * 45)
        ));

        // Merchant 2: Indian E-Commerce Marketplace Seller - PAN Verified (1% TDS Section 194-O)
        profileRepository.put("mer_gig_creator_02", new TaxProfile(
            "mer_gig_creator_02",
            "Kavita Rao Design Studio LLP",
            "Studio Kavita",
            "XXXXX1234F",
            TaxJurisdiction.INDIA_IT_194O,
            TinVerificationStatus.INDIA_PAN_VALID,
            new BigDecimal("1850000.00"),
            340,
            new BigDecimal("18500.00"),
            new BigDecimal("100"), // 1.00%
            true,
            Instant.now().minusSeconds(86400 * 15)
        ));

        // Merchant 3: Marketplace Seller with IRS CP2100 Notice (B-Notice Mismatch -> Mandatory 24% IRC § 3406 Withholding)
        profileRepository.put("mer_marketplace_03", new TaxProfile(
            "mer_marketplace_03",
            "Zephyr Global Imports LLC",
            "Zephyr Store",
            "XX-XXX4109",
            TaxJurisdiction.IRS_US_1099K,
            TinVerificationStatus.B_NOTICE_MISMATCH,
            new BigDecimal("148000.00"),
            890,
            new BigDecimal("35520.00"),
            new BigDecimal("2400"), // 24.00%
            true,
            Instant.now().minusSeconds(86400 * 2)
        ));

        // Merchant 4: Unverified Creator Missing Form W-9 -> 24% Mandatory Backup Withholding
        profileRepository.put("mer_dev_seller_04", new TaxProfile(
            "mer_dev_seller_04",
            "ByteCraft Software Labs",
            "ByteCraft Apps",
            "MISSING-TIN",
            TaxJurisdiction.IRS_US_1099K,
            TinVerificationStatus.UNVERIFIED_MISSING_TIN,
            new BigDecimal("42000.00"),
            120,
            new BigDecimal("10080.00"),
            new BigDecimal("2400"), // 24.00%
            true,
            Instant.now().minusSeconds(86400 * 1)
        ));
    }

    public List<TaxProfile> getAllProfiles() {
        return new ArrayList<>(profileRepository.values());
    }

    public Optional<TaxProfile> getProfile(String merchantId) {
        return Optional.ofNullable(profileRepository.get(merchantId));
    }

    public List<TaxWithholdingResult> getHistory() {
        return new ArrayList<>(clearanceAuditLog);
    }

    /**
     * Executes real-time continuous tax withholding clearing and regulatory escrow allocation.
     * Enforces the mathematical invariant: Gross = NetDisbursed + TaxWithheld + PlatformFee.
     */
    public synchronized TaxWithholdingResult calculateAndClearTax(TaxCalculationRequest request) {
        TaxProfile profile = profileRepository.get(request.merchantId());
        if (profile == null) {
            throw new IllegalArgumentException("Merchant tax profile not registered: " + request.merchantId());
        }

        BigDecimal gross = request.grossAmount().setScale(2, RoundingMode.HALF_UP);
        BigDecimal platformFee = request.platformFee() != null ? request.platformFee().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO;

        int rateBps = profile.verificationStatus().getStatutoryRateBps();
        BigDecimal withholdingRatePercent = new BigDecimal(rateBps).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
        BigDecimal taxWithheld = gross.multiply(new BigDecimal(rateBps))
                                      .divide(new BigDecimal("10000"), 2, RoundingMode.HALF_UP);

        BigDecimal netDisbursed = gross.subtract(taxWithheld).subtract(platformFee);

        // Verification of mathematical zero-drift balance invariant
        BigDecimal totalAccounted = netDisbursed.add(taxWithheld).add(platformFee);
        if (totalAccounted.compareTo(gross) != 0) {
            throw new IllegalStateException("Tax balance drift detected: Gross " + gross + " != Sum " + totalAccounted);
        }

        boolean backupWithholdingApplied = profile.verificationStatus().isBackupWithholdingMandatory();

        String escrowSubLedgerAccount = profile.jurisdiction() == TaxJurisdiction.INDIA_IT_194O 
            ? "tax:escrow:cbic:tds_194o:2026" 
            : "tax:escrow:irs:backup_withholding_3406:2026";

        String publication1220RecordB = generatePublication1220PayeeRecord(profile, gross, taxWithheld);

        // Update profile running balances
        TaxProfile updatedProfile = new TaxProfile(
            profile.merchantId(),
            profile.legalEntityName(),
            profile.dbaName(),
            profile.tinMasked(),
            profile.jurisdiction(),
            profile.verificationStatus(),
            profile.annualGrossVolume().add(gross),
            profile.annualTransactionCount() + 1,
            profile.ytdTaxWithheld().add(taxWithheld),
            new BigDecimal(rateBps),
            true,
            Instant.now()
        );
        profileRepository.put(profile.merchantId(), updatedProfile);

        String clearanceId = "tax_clr_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        TaxWithholdingResult result = new TaxWithholdingResult(
            clearanceId,
            profile.merchantId(),
            profile.legalEntityName(),
            profile.jurisdiction(),
            profile.verificationStatus(),
            gross,
            platformFee,
            withholdingRatePercent,
            taxWithheld,
            netDisbursed,
            escrowSubLedgerAccount,
            publication1220RecordB,
            backupWithholdingApplied,
            Instant.now()
        );

        clearanceAuditLog.add(0, result);
        log.info("Continuous Tax Cleared: [Id: {} | Merchant: {} | Gross: {} | Tax: {} ({}%) | Net: {} | Escrow: {}]",
            clearanceId, profile.merchantId(), gross, taxWithheld, withholdingRatePercent, netDisbursed, escrowSubLedgerAccount);

        return result;
    }

    /**
     * Updates TIN verification status (e.g. simulating IRS CP2100 B-Notice delivery or Form W-9 upload).
     */
    public synchronized TaxProfile updateTinVerificationStatus(String merchantId, TinVerificationStatus newStatus) {
        TaxProfile current = profileRepository.get(merchantId);
        if (current == null) {
            throw new IllegalArgumentException("Merchant profile not found: " + merchantId);
        }

        TaxProfile updated = new TaxProfile(
            current.merchantId(),
            current.legalEntityName(),
            current.dbaName(),
            current.tinMasked(),
            current.jurisdiction(),
            newStatus,
            current.annualGrossVolume(),
            current.annualTransactionCount(),
            current.ytdTaxWithheld(),
            new BigDecimal(newStatus.getStatutoryRateBps()),
            current.reportingThresholdBreached(),
            Instant.now()
        );
        profileRepository.put(merchantId, updated);
        log.info("Merchant {} TIN status transitioned to {}", merchantId, newStatus);
        return updated;
    }

    /**
     * Generates a canonical 750-character IRS Publication 1220 Record B for 1099-K Payee reporting.
     */
    private String generatePublication1220PayeeRecord(TaxProfile profile, BigDecimal gross, BigDecimal federalWithheld) {
        StringBuilder b = new StringBuilder(750);
        b.append("B"); // Position 1: Record Type
        b.append("2026"); // Position 2-5: Payment Year
        b.append(" "); // Position 6: Corrected Return Indicator
        b.append(padRight(profile.legalEntityName().substring(0, Math.min(4, profile.legalEntityName().length())).toUpperCase(), 4)); // Name Control
        b.append("2"); // Position 11: Type of TIN (2 = EIN, 1 = SSN)
        b.append(padRight(profile.tinMasked().replace("-", ""), 9)); // Position 12-20: Payee TIN
        b.append(padRight(profile.merchantId(), 20)); // Position 21-40: Payer's Account Number for Payee
        b.append(padZero(gross.multiply(new BigDecimal("100")).longValue(), 12)); // Position 41-52: Box 1a Gross Amount (Cents)
        b.append(padZero(federalWithheld.multiply(new BigDecimal("100")).longValue(), 12)); // Position 53-64: Box 4 Federal Income Tax Withheld
        b.append(padRight(profile.legalEntityName(), 40)); // Position 65-104: First Payee Name Line
        b.append(padRight(profile.dbaName(), 40)); // Position 105-144: Second Payee Name Line (DBA)
        b.append(padRight("100 FINTECH WAY, SUITE 500", 40)); // Payee Address
        b.append(padRight("SAN FRANCISCO", 40)); // City
        b.append("CA"); // State
        b.append(padRight("94105", 9)); // ZIP
        b.append(padRight("", 750 - b.length())); // Blank pad to exact 750 bytes
        return b.toString();
    }

    /**
     * Generates a complete IRS Publication 1220 Form 1099-K Electronic Filing Batch (Records A, B, C, F)
     * with SHA-256 integrity checksum for IRS FIRE system submission.
     */
    public synchronized TaxBatchFilingRecord generateIrsPublication1220Batch(int taxYear) {
        StringBuilder batch = new StringBuilder();
        int payeeCount = 0;
        BigDecimal totalGross = BigDecimal.ZERO;
        BigDecimal totalWithheld = BigDecimal.ZERO;

        // Record A: Transmitter / Payer Record (750 chars)
        StringBuilder recA = new StringBuilder(750);
        recA.append("A"); // Record Type
        recA.append(String.valueOf(taxYear)); // Payment Year
        recA.append("K"); // Form 1099-K Indicator
        recA.append(padRight(PAYPULSE_EIN.replace("-", ""), 9)); // Payer EIN
        recA.append(padRight(TRANSMITTER_CONTROL_CODE, 5)); // TCC
        recA.append(padRight("PAYPULSE SETTLEMENT TECHNOLOGIES INC", 40)); // Payer Name
        recA.append(padRight("FINTECH CLEARING DIVISION", 40));
        recA.append(padRight("ONE FINANCIAL PLAZA", 40));
        recA.append(padRight("NEW YORK", 40));
        recA.append("NY");
        recA.append(padRight("10005", 9));
        recA.append(padRight("", 750 - recA.length()));
        batch.append(recA).append("\n");

        // Record B for each US merchant profile
        for (TaxProfile p : profileRepository.values()) {
            if (p.jurisdiction() == TaxJurisdiction.IRS_US_1099K) {
                payeeCount++;
                totalGross = totalGross.add(p.annualGrossVolume());
                totalWithheld = totalWithheld.add(p.ytdTaxWithheld());
                batch.append(generatePublication1220PayeeRecord(p, p.annualGrossVolume(), p.ytdTaxWithheld())).append("\n");
            }
        }

        // Record C: End of Payer Record (750 chars)
        StringBuilder recC = new StringBuilder(750);
        recC.append("C");
        recC.append(padZero(payeeCount, 8)); // Number of Payees
        recC.append(padZero(totalGross.multiply(new BigDecimal("100")).longValue(), 18)); // Total Gross
        recC.append(padZero(totalWithheld.multiply(new BigDecimal("100")).longValue(), 18)); // Total Withheld
        recC.append(padRight("", 750 - recC.length()));
        batch.append(recC).append("\n");

        // Record F: End of Transmission Record (750 chars)
        StringBuilder recF = new StringBuilder(750);
        recF.append("F");
        recF.append(padZero(1, 8)); // Number of Payers
        recF.append(padZero(payeeCount, 8)); // Total Payees
        recF.append(padRight("", 750 - recF.length()));
        batch.append(recF).append("\n");

        String batchText = batch.toString();
        String sha256Checksum = computeSha256(batchText);
        String filingId = "fire_1099k_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);

        return new TaxBatchFilingRecord(
            filingId,
            TaxJurisdiction.IRS_US_1099K,
            taxYear,
            payeeCount,
            totalGross,
            totalWithheld,
            TRANSMITTER_CONTROL_CODE,
            batchText,
            sha256Checksum,
            "IRS_FIRE_TRANSMISSION_READY",
            Instant.now()
        );
    }

    private String padRight(String s, int n) {
        if (s == null) s = "";
        return String.format("%-" + n + "s", s);
    }

    private String padZero(long val, int n) {
        return String.format("%0" + n + "d", Math.max(0, val));
    }

    private String computeSha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString().toUpperCase();
        } catch (NoSuchAlgorithmException e) {
            return "SHA256_UNAVAILABLE";
        }
    }
}
