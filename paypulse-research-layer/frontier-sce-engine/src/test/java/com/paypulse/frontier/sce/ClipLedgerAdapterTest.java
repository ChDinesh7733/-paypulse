package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.clip.ClipLedgerAdapter;
import com.paypulse.frontier.sce.clip.ClipMessage;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Bridgeless Cross-Ledger Interoperability Protocol (CLIP) Tests")
class ClipLedgerAdapterTest {

    private final ClipLedgerAdapter clipAdapter = new ClipLedgerAdapter();

    @Test
    @DisplayName("Should prepare and execute atomic bridgeless settlement without bridge tokens")
    void shouldExecuteBridgelessSettlement() {
        String intentId = "CLIP-TEST-001";
        String secret = "PRE_IMAGE_SECRET_98765";
        BigDecimal amount = new BigDecimal("5000000.00");

        BigDecimal jpmcInitial = clipAdapter.getBalance("LEDGER-CANTON-JPMC", "USD");
        BigDecimal goldmanInitial = clipAdapter.getBalance("LEDGER-BESU-GOLDMAN", "USD");

        // 1. Prepare intent (locks native source capital)
        ClipMessage msg = clipAdapter.prepareBridgelessIntent(intentId,
                "LEDGER-CANTON-JPMC", "LEDGER-BESU-GOLDMAN",
                amount, "USD", secret, 60000);

        assertNotNull(msg);
        assertEquals(ClipMessage.ClipMessageType.INTENT_PREPARE, msg.getMessageType());
        assertEquals(jpmcInitial.subtract(amount), clipAdapter.getBalance("LEDGER-CANTON-JPMC", "USD"));

        // 2. Reveal pre-image secret to execute settlement
        boolean settled = clipAdapter.executeBridgelessSettlement(intentId, secret);
        assertTrue(settled);
        assertEquals(goldmanInitial.add(amount), clipAdapter.getBalance("LEDGER-BESU-GOLDMAN", "USD"));
    }

    @Test
    @DisplayName("Should execute compensating rollback restoring sovereign balance on timeout/failure")
    void shouldCompensateRollbackOnFailure() {
        String intentId = "CLIP-TEST-002";
        String secret = "SECRET_ROLLBACK_TEST";
        BigDecimal amount = new BigDecimal("2000000.00");

        BigDecimal initialCanton = clipAdapter.getBalance("LEDGER-CANTON-JPMC", "USD");

        clipAdapter.prepareBridgelessIntent(intentId,
                "LEDGER-CANTON-JPMC", "LEDGER-BESU-GOLDMAN",
                amount, "USD", secret, 60000);

        assertEquals(initialCanton.subtract(amount), clipAdapter.getBalance("LEDGER-CANTON-JPMC", "USD"));

        // Compensate rollback
        boolean compensated = clipAdapter.compensateRollback(intentId);
        assertTrue(compensated);
        assertEquals(initialCanton, clipAdapter.getBalance("LEDGER-CANTON-JPMC", "USD"),
                "Sovereign balance must be completely restored with zero trapped capital");
    }
}
