package com.paypulse.payment.ilp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class InterledgerServiceTest {

    private InterledgerService service;

    @BeforeEach
    void setUp() {
        service = new InterledgerService();
    }

    @Test
    @DisplayName("Verify Baseline Seeding and Packet Integrity")
    void testBaselineSeedingAndPacketIntegrity() {
        List<IlpPaymentPacket> packets = service.getAllPackets();
        assertEquals(2, packets.size());

        IlpPaymentPacket packet1 = service.getPacket("ILP-PACKET-1001").orElseThrow();
        assertEquals("FULFILLED", packet1.status());
        assertNotNull(packet1.preimageHex());
        assertEquals(3, packet1.hops().size());

        IlpPaymentPacket packet2 = service.getPacket("ILP-PACKET-1002").orElseThrow();
        assertEquals("PREPARED", packet2.status());
        assertEquals(3, packet2.hops().size());
        for (IlpHopRecord hop : packet2.hops()) {
            assertEquals(HtlcContractStatus.LOCKED, hop.status());
        }
    }

    @Test
    @DisplayName("Verify Cascading Timelock Invariant (T1 > T2 > T3)")
    void testCascadingTimelockInvariant() {
        PrepareIlpTransferRequest req = new PrepareIlpTransferRequest(
                "g.us.alice",
                "g.uk.bob",
                new BigDecimal("50000.00"),
                "USD",
                "GBP"
        );

        IlpPaymentPacket packet = service.prepareTransfer(req);
        assertNotNull(packet);
        assertEquals(3, packet.hops().size());

        IlpHopRecord hop1 = packet.hops().get(0);
        IlpHopRecord hop2 = packet.hops().get(1);
        IlpHopRecord hop3 = packet.hops().get(2);

        // Timelock must strictly decrease along the chain
        assertTrue(hop1.timelockEpochMs() > hop2.timelockEpochMs(), "T1 must be strictly greater than T2");
        assertTrue(hop2.timelockEpochMs() > hop3.timelockEpochMs(), "T2 must be strictly greater than T3");

        // Minimum safety buffer between hops must be >= 1 hour (3,600,000 ms)
        assertTrue(hop1.timelockEpochMs() - hop2.timelockEpochMs() >= 3600_000L);
        assertTrue(hop2.timelockEpochMs() - hop3.timelockEpochMs() >= 3600_000L);
    }

    @Test
    @DisplayName("Verify Cryptographic SHA-256 Pre-image & Condition Hash")
    void testCryptographicSha256ConditionVerification() {
        PrepareIlpTransferRequest req = new PrepareIlpTransferRequest(
                "g.us.alice",
                "g.in.raj",
                new BigDecimal("15000.00"),
                "USD",
                "INR"
        );

        IlpPaymentPacket packet = service.prepareTransfer(req);
        String preimageHex = packet.preimageHex();
        String conditionHashHex = packet.conditionHashHex();

        // Calculate independent SHA-256
        String calculatedCondition = InterledgerService.sha256Hex(InterledgerService.hexToBytes(preimageHex));
        assertEquals(conditionHashHex, calculatedCondition, "SHA-256(preimage) must exactly match condition hash");
    }

    @Test
    @DisplayName("Verify Successful Atomic Multi-Hop Settlement via Pre-image Revelation")
    void testSuccessfulAtomicMultiHopSettlement() {
        IlpPaymentPacket packet2 = service.getPacket("ILP-PACKET-1002").orElseThrow();
        assertEquals("PREPARED", packet2.status());

        // Reveal the secret pre-image
        FulfillIlpTransferRequest fulfillReq = new FulfillIlpTransferRequest("ILP-PACKET-1002", packet2.preimageHex());
        IlpPaymentPacket fulfilledPacket = service.fulfillTransfer(fulfillReq);

        assertEquals("FULFILLED", fulfilledPacket.status());
        assertEquals(packet2.preimageHex(), fulfilledPacket.preimageHex());

        // All hops must be FULFILLED with timestamps recorded
        for (IlpHopRecord hop : fulfilledPacket.hops()) {
            assertEquals(HtlcContractStatus.FULFILLED, hop.status());
            assertNotNull(hop.fulfilledAtEpochMs());
        }
    }

    @Test
    @DisplayName("Verify Invalid Pre-image Rejection")
    void testInvalidPreimageRejection() {
        // Submit an invalid 32-byte dummy hex pre-image
        String bogusPreimage = "00112233445566778899aabbccddeeff00112233445566778899aabbccddeeff";
        FulfillIlpTransferRequest fulfillReq = new FulfillIlpTransferRequest("ILP-PACKET-1002", bogusPreimage);

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> service.fulfillTransfer(fulfillReq));
        assertTrue(ex.getMessage().contains("Cryptographic condition mismatch"));

        // Verify packet is still LOCKED and not settled
        IlpPaymentPacket packet = service.getPacket("ILP-PACKET-1002").orElseThrow();
        assertEquals("PREPARED", packet.status());
    }

    @Test
    @DisplayName("Verify Expired Timelock Sweep and Automated Escrow Refunding")
    void testExpiredTimelockSweepAndAutomatedRefund() {
        PrepareIlpTransferRequest req = new PrepareIlpTransferRequest(
                "g.us.alice",
                "g.uk.bob",
                new BigDecimal("10000.00"),
                "USD",
                "GBP"
        );
        IlpPaymentPacket packet = service.prepareTransfer(req);

        // Fast-forward simulated time by 4 hours (14,400,000 ms) to trigger expiration across all hops
        service.advanceSimulatedTime(14_400_000L);

        List<IlpPaymentPacket> refundedPackets = service.sweepExpiredContracts();
        assertFalse(refundedPackets.isEmpty());

        IlpPaymentPacket updatedPacket = service.getPacket(packet.packetId()).orElseThrow();
        assertEquals("EXPIRED_REFUNDED", updatedPacket.status());

        for (IlpHopRecord hop : updatedPacket.hops()) {
            assertEquals(HtlcContractStatus.EXPIRED_REFUNDED, hop.status());
        }
    }

    @Test
    @DisplayName("Verify Cannot Fulfill After Timelock Expired")
    void testCannotFulfillAfterTimelockExpired() {
        IlpPaymentPacket packet2 = service.getPacket("ILP-PACKET-1002").orElseThrow();

        // Fast-forward simulated time by 4 hours
        service.advanceSimulatedTime(14_400_000L);

        FulfillIlpTransferRequest req = new FulfillIlpTransferRequest("ILP-PACKET-1002", packet2.preimageHex());
        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> service.fulfillTransfer(req));
        assertTrue(ex.getMessage().contains("Timelock expired"));
    }

    @Test
    @DisplayName("Verify Connector Fee Deduction Invariant")
    void testConnectorFeeDeductionInvariant() {
        PrepareIlpTransferRequest req = new PrepareIlpTransferRequest(
                "g.us.alice",
                "g.uk.bob",
                new BigDecimal("100000.00"),
                "USD",
                "GBP"
        );

        IlpPaymentPacket packet = service.prepareTransfer(req);
        assertTrue(packet.totalConnectorFees().compareTo(BigDecimal.ZERO) > 0);

        IlpHopRecord hop1 = packet.hops().get(0);
        assertEquals(0, new BigDecimal("100.00").compareTo(hop1.connectorFee())); // 0.10% of $100k = $100.00
    }
}
