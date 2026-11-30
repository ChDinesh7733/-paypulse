package com.paypulse.payment.ach;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class AchClearingService {

    private static final Logger log = LoggerFactory.getLogger(AchClearingService.class);

    // Standard PayPulse Clearing ODFI parameters
    public static final String ODFI_ROUTING = "12100035"; // Wells Fargo / PayPulse Clearing (8 digits)
    public static final String ODFI_CHECK_DIGIT = "8";   // Full 9 digits: 121000358
    public static final String PAYPULSE_TAX_ID = "1849201928";
    public static final String PAYPULSE_COMPANY_NAME = "PAYPULSE INC";
    public static final String IMMEDIATE_DEST_ROUTING = " 021000021"; // FRB NY FedACH
    public static final String IMMEDIATE_ORIGIN_ID = " 184920192";

    private final Map<String, AchEntryRecord> entryStore = new ConcurrentHashMap<>();
    private final List<AchFileRecord> generatedFiles = new CopyOnWriteArrayList<>();

    public AchClearingService() {
        seedInitialAchBatches();
    }

    public synchronized void seedInitialAchBatches() {
        entryStore.clear();
        generatedFiles.clear();

        Instant now = Instant.now();

        // Entry 1: Consumer Monthly Subscription (Netflix / PayPulse - WEB Debit $24.99)
        AchEntryRecord e1 = new AchEntryRecord(
            "ACH-ENT-001", ODFI_ROUTING + "0000001", "Jessica Pearson", "021000021",
            "9876543210", new BigDecimal("24.99"), AchTransactionCode.CHECKING_DEBIT,
            AchSecCode.WEB, "SUB PAYMENT", "SETTLED", null, 0, now.minusSeconds(172800), now.minusSeconds(86400)
        );
        registerEntry(e1);

        // Entry 2: Corporate Payroll Direct Deposit (PPD Credit $4,250.00)
        AchEntryRecord e2 = new AchEntryRecord(
            "ACH-ENT-002", ODFI_ROUTING + "0000002", "Harvey Specter", "121000358",
            "1122334455", new BigDecimal("4250.00"), AchTransactionCode.CHECKING_CREDIT,
            AchSecCode.PPD, "SALARY PAY", "SETTLED", null, 0, now.minusSeconds(172800), now.minusSeconds(86400)
        );
        registerEntry(e2);

        // Entry 3: B2B Supplier Invoice Collection (CCD Debit $18,500.00)
        AchEntryRecord e3 = new AchEntryRecord(
            "ACH-ENT-003", ODFI_ROUTING + "0000003", "Stark Logistics LLC", "071000013",
            "5544332211", new BigDecimal("18500.00"), AchTransactionCode.CHECKING_DEBIT,
            AchSecCode.CCD, "INVOICE 991", "SETTLED", null, 0, now.minusSeconds(172800), now.minusSeconds(86400)
        );
        registerEntry(e3);

        // Entry 4: Returned Direct Debit (R01 Insufficient Funds - under active retry)
        AchEntryRecord e4 = new AchEntryRecord(
            "ACH-ENT-004", ODFI_ROUTING + "0000004", "Daniel Hardman", "021000021",
            "4433221100", new BigDecimal("350.00"), AchTransactionCode.CHECKING_DEBIT,
            AchSecCode.PPD, "GYM DUES", "RETRY_QUEUED", AchReturnCode.R01, 1, now.minusSeconds(86400), null
        );
        registerEntry(e4);

        // Entry 5: Zero-Dollar Account Verification ($0.00 PRENOTE)
        AchEntryRecord e5 = new AchEntryRecord(
            "ACH-ENT-005", ODFI_ROUTING + "0000005", "Rachel Zane", "021000021",
            "7788990011", BigDecimal.ZERO, AchTransactionCode.PRENOTE_CHECKING_DEBIT,
            AchSecCode.PPD, "PRENOTE", "SETTLED", null, 0, now.minusSeconds(86400), now.minusSeconds(3600)
        );
        registerEntry(e5);

        // Generate baseline NACHA file bundle
        generateNachaFile(List.of(e1, e2, e3, e4, e5));
        log.info("Seeded 5 baseline ACH entries and generated baseline NACHA file bundle");
    }

    private void registerEntry(AchEntryRecord entry) {
        entryStore.put(entry.entryId(), entry);
    }

    public List<AchEntryRecord> getAllEntries() {
        return new ArrayList<>(entryStore.values());
    }

    public Optional<AchEntryRecord> getEntryById(String entryId) {
        return Optional.ofNullable(entryStore.get(entryId));
    }

    public List<AchFileRecord> getAllGeneratedFiles() {
        return new ArrayList<>(generatedFiles);
    }

    /**
     * Validates an ABA Routing Number using the standard Federal Reserve checksum formula:
     * (3(d1+d4+d7) + 7(d2+d5+d8) + 1(d3+d6+d9)) % 10 == 0
     */
    public boolean isValidAbaRouting(String routing) {
        if (routing == null || !routing.matches("^\\d{9}$")) {
            return false;
        }
        int[] d = routing.chars().map(c -> c - '0').toArray();
        int sum = 3 * (d[0] + d[3] + d[6]) +
                  7 * (d[1] + d[4] + d[7]) +
                  1 * (d[2] + d[5] + d[8]);
        return sum % 10 == 0;
    }

    /**
     * Originates a new ACH Direct Debit or Direct Deposit entry.
     */
    public synchronized AchEntryRecord originateEntry(AchDirectDebitRequest request) {
        if (!isValidAbaRouting(request.routingNumber())) {
            throw new IllegalArgumentException("Invalid ABA 9-Digit Routing Number Checksum: " + request.routingNumber());
        }

        String entryId = "ACH-ENT-" + (1000 + new Random().nextInt(9000));
        String traceNumber = ODFI_ROUTING + String.format("%07d", entryStore.size() + 1);
        BigDecimal amount = request.transactionCode().isPrenote() ? BigDecimal.ZERO : request.amount().setScale(2, RoundingMode.HALF_UP);

        AchEntryRecord record = new AchEntryRecord(
            entryId,
            traceNumber,
            request.individualName().toUpperCase(),
            request.routingNumber(),
            request.accountNumber(),
            amount,
            request.transactionCode(),
            request.secCode(),
            request.paymentDescription().toUpperCase(),
            "PENDING_ORIGINATION",
            null,
            0,
            Instant.now(),
            null
        );

        registerEntry(record);
        log.info("Originated ACH Entry: [ID: {} | Trace: {} | Name: {} | Amount: ${} | Code: {}]",
            entryId, traceNumber, record.individualName(), amount, request.transactionCode());

        // Re-generate file with all active entries
        generateNachaFile(new ArrayList<>(entryStore.values()));
        return record;
    }

    /**
     * Processes an incoming NACHA Return file (e.g. R01 NSF, R02 Closed, R07 Revoked, R10 Unauthorized).
     */
    public synchronized AchEntryRecord processReturn(AchReturnNotification notification) {
        AchEntryRecord existing = entryStore.values().stream()
            .filter(e -> e.traceNumber().equals(notification.traceNumber()))
            .findFirst()
            .orElseThrow(() -> new NoSuchElementException("ACH Entry not found for Trace Number: " + notification.traceNumber()));

        AchReturnCode code = notification.returnCode();
        int newRetryCount = existing.retryCount() + 1;
        String newStatus;

        if (code.isRetryEligible() && newRetryCount <= 2) {
            newStatus = "RETRY_QUEUED"; // Soft retry up to 2 times under NACHA rules
        } else {
            newStatus = "RETURNED";
        }

        AchEntryRecord updated = new AchEntryRecord(
            existing.entryId(),
            existing.traceNumber(),
            existing.individualName(),
            existing.routingNumber(),
            existing.accountNumber(),
            existing.amount(),
            existing.transactionCode(),
            existing.secCode(),
            existing.paymentDescription(),
            newStatus,
            code,
            newRetryCount,
            existing.createdAt(),
            null
        );

        registerEntry(updated);
        log.warn("ACH Return Processed: [Trace: {} | Code: {} | Reason: {} | New Status: {} | Retry: {}]",
            existing.traceNumber(), code.getCode(), code.getReason(), newStatus, newRetryCount);

        generateNachaFile(new ArrayList<>(entryStore.values()));
        return updated;
    }

    /**
     * Generates a fully compliant 94-character fixed-width NACHA ACH electronic transmission file.
     * Enforces the mathematical Entry Hash modulo 10^10 and 10-line block padding.
     */
    public synchronized AchFileRecord generateNachaFile(List<AchEntryRecord> entries) {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        String dateYYMMDD = today.format(DateTimeFormatter.ofPattern("yyMMdd"));
        String timeHHMM = now.format(DateTimeFormatter.ofPattern("HHmm"));

        String fileId = "NACHA-" + today.format(DateTimeFormatter.BASIC_ISO_DATE) + "-" + String.format("%04d", new Random().nextInt(1000));
        StringBuilder sb = new StringBuilder();

        // 1. FILE HEADER RECORD (Record Type 1) - EXACTLY 94 Characters
        // 1 01 (Priority) + Immediate Dest (10) + Immediate Origin (10) + File Date (6) + File Time (4) +
        // File ID Mod (1) + Record Size 094 (3) + Blocking 10 (2) + Format 1 (1) + Dest Name (23) + Origin Name (23) + Ref Code (8) = 94
        String fileHeader = String.format("101%-10s%-10s%s%sA094101%-23s%-23s%-8s",
            IMMEDIATE_DEST_ROUTING,
            IMMEDIATE_ORIGIN_ID,
            dateYYMMDD,
            timeHHMM,
            padRight("FRB NY FEDACH", 23),
            padRight(PAYPULSE_COMPANY_NAME, 23),
            padRight(fileId.substring(0, Math.min(fileId.length(), 8)), 8)
        );
        sb.append(ensure94(fileHeader)).append("\n");

        // 2. COMPANY / BATCH HEADER RECORD (Record Type 5) - EXACTLY 94 Characters
        // 5 + Service Class 200 (Mixed) + Company Name (16) + Discretionary (20) + Company ID (10) +
        // SEC Code (3) + Entry Desc (10) + Desc Date (6) + Eff Date (6) + Settle (3) + Orig Status 1 (1) + Orig DFI (8) + Batch Num (7) = 94
        int batchNumber = 1;
        String batchHeader = String.format("5200%-16s%-20s%-10sPPD%-10s%s%s   1%8s%07d",
            padRight(PAYPULSE_COMPANY_NAME, 16),
            padRight("DIRECT DEBIT", 20),
            padRight(PAYPULSE_TAX_ID, 10),
            padRight("PAYPULSE", 10),
            dateYYMMDD,
            dateYYMMDD,
            ODFI_ROUTING,
            batchNumber
        );
        sb.append(ensure94(batchHeader)).append("\n");

        // 3. ENTRY DETAIL RECORDS (Record Type 6)
        long batchEntryHash = 0;
        BigDecimal batchDebitAmount = BigDecimal.ZERO;
        BigDecimal batchCreditAmount = BigDecimal.ZERO;
        int entryCount = 0;

        for (AchEntryRecord e : entries) {
            entryCount++;
            String receivingDfi8 = e.routingNumber().substring(0, 8);
            String checkDigit = e.routingNumber().substring(8, 9);
            long dfiNum = Long.parseLong(receivingDfi8);
            batchEntryHash = (batchEntryHash + dfiNum) % 10000000000L;

            long amountCents = e.amount().multiply(new BigDecimal(100)).longValue();
            if (e.transactionCode().isDebit()) {
                batchDebitAmount = batchDebitAmount.add(e.amount());
            } else {
                batchCreditAmount = batchCreditAmount.add(e.amount());
            }

            // Record Type 6: 6 + Tx Code (2) + Recv DFI (8) + Check Digit (1) + DFI Acct (17) + Amount (10) +
            // Ind ID (15) + Ind Name (22) + Discretionary (2) + Addenda Ind (1) + Trace Num (15) = 94
            String entryDetail = String.format("6%2s%8s%1s%-17s%010d%-15s%-22s  0%15s",
                e.transactionCode().getCode(),
                receivingDfi8,
                checkDigit,
                padRight(e.accountNumber(), 17),
                amountCents,
                padRight(e.entryId(), 15),
                padRight(e.individualName(), 22),
                e.traceNumber()
            );
            sb.append(ensure94(entryDetail)).append("\n");
        }

        // 4. BATCH CONTROL RECORD (Record Type 8) - EXACTLY 94 Characters
        // 8 + Service Class 200 + Entry Count (6) + Entry Hash (10) + Total Debit Cents (12) + Total Credit Cents (12) +
        // Company ID (10) + Auth Code (19) + Reserved (6) + Orig DFI (8) + Batch Num (7) = 94
        long debitCents = batchDebitAmount.multiply(new BigDecimal(100)).longValue();
        long creditCents = batchCreditAmount.multiply(new BigDecimal(100)).longValue();

        String batchControl = String.format("8200%06d%010d%012d%012d%-10s%-19s      %8s%07d",
            entryCount,
            batchEntryHash,
            debitCents,
            creditCents,
            padRight(PAYPULSE_TAX_ID, 10),
            padRight("", 19),
            ODFI_ROUTING,
            batchNumber
        );
        sb.append(ensure94(batchControl)).append("\n");

        // 5. FILE CONTROL RECORD (Record Type 9) - EXACTLY 94 Characters
        // Calculate Block Count: total lines so far + 1 (for record 9), divided by 10 (ceiling)
        int currentRecords = 1 + 1 + entryCount + 1 + 1; // 1 (FileHdr) + 1 (BatchHdr) + entries + 1 (BatchCtl) + 1 (FileCtl)
        int blockCount = (int) Math.ceil((double) currentRecords / 10.0);

        String fileControl = String.format("9%06d%06d%06d%010d%012d%012d%-39s",
            1, // 1 batch
            blockCount,
            entryCount,
            batchEntryHash,
            debitCents,
            creditCents,
            padRight("", 39)
        );
        sb.append(ensure94(fileControl)).append("\n");

        // 6. BLOCK PADDING: Pad with lines of 9s so total line count is multiple of 10
        int remainder = currentRecords % 10;
        if (remainder != 0) {
            int linesToPad = 10 - remainder;
            String padLine = "9".repeat(94);
            for (int p = 0; p < linesToPad; p++) {
                sb.append(padLine).append("\n");
            }
        }

        String nachaContent = sb.toString();
        String checksum = calculateSha256(nachaContent);

        AchBatchRecord batchRecord = new AchBatchRecord(
            batchNumber,
            AchSecCode.PPD,
            PAYPULSE_COMPANY_NAME,
            PAYPULSE_TAX_ID,
            "DIRECT DEBIT",
            entries,
            batchEntryHash,
            batchDebitAmount,
            batchCreditAmount,
            entryCount,
            nachaContent
        );

        AchFileRecord fileRecord = new AchFileRecord(
            fileId,
            IMMEDIATE_DEST_ROUTING,
            IMMEDIATE_ORIGIN_ID,
            "FRB NY FEDACH",
            PAYPULSE_COMPANY_NAME,
            List.of(batchRecord),
            1,
            blockCount,
            entryCount,
            batchEntryHash,
            batchDebitAmount,
            batchCreditAmount,
            nachaContent,
            checksum,
            Instant.now()
        );

        generatedFiles.add(0, fileRecord);
        log.info("NACHA File Generated: [ID: {} | Blocks: {} | Entries: {} | Debits: ${} | Credits: ${} | Hash: {}]",
            fileId, blockCount, entryCount, batchDebitAmount, batchCreditAmount, batchEntryHash);

        return fileRecord;
    }

    private String ensure94(String str) {
        if (str.length() == 94) return str;
        if (str.length() < 94) return padRight(str, 94);
        return str.substring(0, 94);
    }

    private String padRight(String s, int n) {
        if (s == null) s = "";
        return String.format("%-" + n + "s", s);
    }

    private String calculateSha256(String data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            return "CHECKSUM_ERROR";
        }
    }
}
