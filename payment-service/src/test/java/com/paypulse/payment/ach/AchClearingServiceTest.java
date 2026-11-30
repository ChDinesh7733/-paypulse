package com.paypulse.payment.ach;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AchClearingServiceTest {

    private AchClearingService achService;

    @BeforeEach
    void setUp() {
        achService = new AchClearingService();
    }

    @Test
    @DisplayName("Test 1: NACHA Record Fixed-Width Compliance (Every Line Exactly 94 Characters)")
    void testNachaRecord94CharacterLineWidth() {
        List<AchFileRecord> files = achService.getAllGeneratedFiles();
        assertFalse(files.isEmpty(), "Generated NACHA files must not be empty");

        AchFileRecord latestFile = files.get(0);
        String[] lines = latestFile.nachaFileContent().split("\n");

        assertTrue(lines.length > 0, "NACHA file must have records");

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];
            assertEquals(94, line.length(), "NACHA Record at line " + (i + 1) + " must be strictly 94 characters wide. Content: [" + line + "]");
        }
    }

    @Test
    @DisplayName("Test 2: NACHA 10-Line Blocking Factor Padding Invariant")
    void testNachaBlockingFactorPadding() {
        AchFileRecord file = achService.getAllGeneratedFiles().get(0);
        String[] lines = file.nachaFileContent().split("\n");

        assertEquals(0, lines.length % 10, "Total NACHA line count (" + lines.length + ") must be an exact multiple of 10 under NACHA blocking factor rules");
        assertEquals(lines.length / 10, file.totalBlockCount(), "File block count must equal lines / 10");
    }

    @Test
    @DisplayName("Test 3: Mathematical Entry Hash Invariant (Sum of 8-Digit Routing Numbers Modulo 10^10)")
    void testMathematicalEntryHashInvariant() {
        AchFileRecord file = achService.getAllGeneratedFiles().get(0);
        long expectedHash = 0;

        for (AchBatchRecord batch : file.batches()) {
            for (AchEntryRecord entry : batch.entries()) {
                long routing8 = Long.parseLong(entry.routingNumber().substring(0, 8));
                expectedHash = (expectedHash + routing8) % 10000000000L;
            }
        }

        assertEquals(expectedHash, file.fileEntryHash(), "NACHA File Entry Hash must exactly equal the sum of 8-digit routing numbers modulo 10^10");
    }

    @Test
    @DisplayName("Test 4: ABA Routing Number 9-Digit Checksum Validation")
    void testAbaRoutingNumberChecksumValidation() {
        // Valid Federal Reserve routings
        assertTrue(achService.isValidAbaRouting("021000021"), "FRB New York (021000021) must be valid");
        assertTrue(achService.isValidAbaRouting("121000358"), "Wells Fargo SF (121000358) must be valid");
        assertTrue(achService.isValidAbaRouting("071000013"), "FRB Chicago (071000013) must be valid");

        // Invalid routings
        assertFalse(achService.isValidAbaRouting("123456789"), "Arbitrary routing must fail checksum");
        assertFalse(achService.isValidAbaRouting("000000001"), "Invalid check digit must fail");
        assertFalse(achService.isValidAbaRouting("02100002"), "Fewer than 9 digits must fail");
    }

    @Test
    @DisplayName("Test 5: Zero-Dollar Account Verification (PRENOTE) Handling")
    void testPrenoteZeroDollarHandling() {
        AchDirectDebitRequest prenoteReq = new AchDirectDebitRequest(
            "Mike Ross", "021000021", "1234567890",
            new BigDecimal("500.00"), // Even if amount passed, PRENOTE must force $0.00
            AchTransactionCode.PRENOTE_CHECKING_DEBIT,
            AchSecCode.PPD, "PRENOTE PING"
        );

        AchEntryRecord entry = achService.originateEntry(prenoteReq);

        assertNotNull(entry);
        assertTrue(entry.amount().compareTo(BigDecimal.ZERO) == 0, "PRENOTE entries must strictly have $0.00 dollar amount");
        assertTrue(entry.transactionCode().isPrenote());
        assertEquals("Mike Ross".toUpperCase(), entry.individualName());
    }

    @Test
    @DisplayName("Test 6: NACHA Return Code R01 (Insufficient Funds) Triggers Soft Retry Queue")
    void testReturnCodeR01RetryEligibility() {
        AchEntryRecord entry = achService.getAllEntries().get(0);
        String trace = entry.traceNumber();

        AchReturnNotification notif = new AchReturnNotification(trace, AchReturnCode.R01, "NSF on primary checking");
        AchEntryRecord returned = achService.processReturn(notif);

        assertEquals("RETRY_QUEUED", returned.status(), "R01 NSF must be marked RETRY_QUEUED on attempt 1");
        assertEquals(AchReturnCode.R01, returned.returnCode());
        assertEquals(1, returned.retryCount());
    }

    @Test
    @DisplayName("Test 7: NACHA Return Code R07 (Authorization Revoked) Ceases Debits Without Retry")
    void testReturnCodeR07AuthorizationRevoked() {
        AchEntryRecord entry = achService.getAllEntries().get(1);
        String trace = entry.traceNumber();

        AchReturnNotification notif = new AchReturnNotification(trace, AchReturnCode.R07, "Customer revoked direct debit consent");
        AchEntryRecord returned = achService.processReturn(notif);

        assertEquals("RETURNED", returned.status(), "R07 Revocation must strictly be marked RETURNED without retry");
        assertFalse(returned.returnCode().isRetryEligible(), "R07 must not be eligible for retry");
    }
}
