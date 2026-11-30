package com.paypulse.frontier.mesh;

import com.paypulse.frontier.mesh.model.MpcThresholdSignature;
import com.paypulse.frontier.mesh.service.MpcThresholdCustodyEngine;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Shamir-FROST 2-of-3 MPC Threshold Custody Engine Tests")
class MpcThresholdSigningTest {

    private final MpcThresholdCustodyEngine mpcEngine = new MpcThresholdCustodyEngine();

    @Test
    @DisplayName("Should produce valid threshold signature using nodes [1, 2]")
    void shouldSignWithNodes1And2() {
        String msg = "SETTLEMENT_PAYMENT_PAYLOAD_HASH_001";
        MpcThresholdSignature sig = mpcEngine.executeThresholdSign(msg, List.of(1, 2));

        assertNotNull(sig);
        assertTrue(sig.isThresholdSatisfied());
        assertEquals(List.of(1, 2), sig.getParticipatingIndices());
        assertNotNull(sig.getAggregatedSignatureHex());
        assertTrue(sig.getAggregatedSignatureHex().startsWith("0x"));
    }

    @Test
    @DisplayName("Should produce valid threshold signature using alternative node combination [1, 3]")
    void shouldSignWithNodes1And3() {
        String msg = "SETTLEMENT_PAYMENT_PAYLOAD_HASH_002";
        MpcThresholdSignature sig = mpcEngine.executeThresholdSign(msg, List.of(1, 3));

        assertNotNull(sig);
        assertTrue(sig.isThresholdSatisfied());
        assertEquals(List.of(1, 3), sig.getParticipatingIndices());
        assertNotNull(sig.getAggregatedSignatureHex());
    }

    @Test
    @DisplayName("Should reject threshold signing when fewer than 2 nodes participate")
    void shouldRejectUnderThreshold() {
        String msg = "INVALID_UNDER_THRESHOLD_MSG";
        assertThrows(IllegalArgumentException.class, () ->
                mpcEngine.executeThresholdSign(msg, List.of(1)));
    }
}
