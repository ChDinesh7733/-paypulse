package com.paypulse.frontier.sce;

import com.paypulse.frontier.sce.model.CrossRailStateVector;
import com.paypulse.frontier.sce.model.CrossRailStatus;
import com.paypulse.frontier.sce.model.RailType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("SCE Cross-Rail State Vector Chained Cryptographic Invariant Tests")
class SceStateVectorTest {

    @Test
    @DisplayName("Should increment sequence and cryptographically chain HMAC hash across state mutations")
    void shouldIncrementSequenceAndChainHash() {
        long now = System.currentTimeMillis();
        CrossRailStateVector vector = CrossRailStateVector.builder()
                .gtxId("GTX-TEST-001")
                .sequenceNumber(0)
                .hlcTimestamp(now)
                .sourceRail(RailType.RTGS_INSTITUTIONAL)
                .destinationRail(RailType.FAST_PAYMENT_SYSTEM)
                .sourceAmount(new BigDecimal("500000.00"))
                .sourceCurrency("INR")
                .targetAmount(new BigDecimal("500000.00"))
                .targetCurrency("INR")
                .status(CrossRailStatus.INITIALIZED)
                .stateVectorHash("GENESIS-GTX-TEST-001")
                .createdAt(now)
                .updatedAt(now)
                .build();

        String genesisHash = vector.getStateVectorHash();

        // Transition 1: Envelope Synced
        vector.setStatus(CrossRailStatus.COMPLIANCE_ATTACHED);
        vector.recordTransition("ENVELOPE_VALIDATED", "LEI=9845000ABCD123456789", now + 10);
        String hash1 = vector.getStateVectorHash();

        assertNotEquals(genesisHash, hash1, "State hash must mutate on state transition");
        assertEquals(1, vector.getSequenceNumber(), "Sequence number must increment monotonically");
        assertTrue(vector.getHlcTimestamp() >= now + 10);

        // Transition 2: Source Locked
        vector.setStatus(CrossRailStatus.SOURCE_RESERVE_LOCKED);
        vector.recordTransition("SOURCE_LOCKED", "Locked on RTGS", now + 20);
        String hash2 = vector.getStateVectorHash();

        assertNotEquals(hash1, hash2, "State hash must chain forward");
        assertEquals(2, vector.getSequenceNumber());
        assertEquals(2, vector.getAuditTrail().size());
    }
}
