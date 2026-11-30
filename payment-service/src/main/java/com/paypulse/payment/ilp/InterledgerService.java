package com.paypulse.payment.ilp;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * W3C / RFC 4204 Interledger Protocol (ILP) Multi-Hop Payment Engine.
 * Implements Hash Time-Locked Contracts (HTLC), descending cascading timelocks,
 * cryptographic SHA-256 pre-image verification, reverse-path atomic settlement,
 * and automated escrow refund on timelock expiration.
 */
@Service
public class InterledgerService {

    private static final Logger log = LoggerFactory.getLogger(InterledgerService.class);
    private static final MathContext MC = new MathContext(10, RoundingMode.HALF_UP);
    private static final long SAFETY_MARGIN_MS = 3600_000L; // 1 hour per hop

    private final Map<String, IlpPaymentPacket> packets = new ConcurrentHashMap<>();
    private final SecureRandom secureRandom = new SecureRandom();
    private final AtomicLong packetCounter = new AtomicLong(1000);
    private final AtomicLong contractCounter = new AtomicLong(5000);

    // Simulated Time Offset (for testing timelock expiry sweeps)
    private volatile long simulatedTimeOffsetMs = 0;

    public InterledgerService() {
        seedBaselineData();
    }

    public synchronized void seedBaselineData() {
        packets.clear();
        simulatedTimeOffsetMs = 0;

        // Seed Packet 1: Alice USD -> Bob GBP (Already FULFILLED)
        byte[] pre1 = new byte[32];
        secureRandom.nextBytes(pre1);
        String preHex1 = bytesToHex(pre1);
        String condHex1 = sha256Hex(pre1);

        long now = System.currentTimeMillis();
        long t1 = now + 3 * SAFETY_MARGIN_MS;
        long t2 = now + 2 * SAFETY_MARGIN_MS;
        long t3 = now + SAFETY_MARGIN_MS;

        List<IlpHopRecord> hops1 = List.of(
                new IlpHopRecord(1, "HTLC-5001", "LEDGER-USD-CORE", "g.us.paypulse.alice", "g.connector.titan",
                        new BigDecimal("10000.00"), "USD", new BigDecimal("10.00"), t1, HtlcContractStatus.FULFILLED, now + 500),
                new IlpHopRecord(2, "HTLC-5002", "LEDGER-EUR-CBDC", "g.connector.titan", "g.connector.apex",
                        new BigDecimal("9190.00"), "EUR", new BigDecimal("7.35"), t2, HtlcContractStatus.FULFILLED, now + 400),
                new IlpHopRecord(3, "HTLC-5003", "LEDGER-GBP-FASTER", "g.connector.apex", "g.uk.fps.bob",
                        new BigDecimal("7842.10"), "GBP", BigDecimal.ZERO, t3, HtlcContractStatus.FULFILLED, now + 300)
        );

        packets.put("ILP-PACKET-1001", new IlpPaymentPacket(
                "ILP-PACKET-1001",
                "g.us.paypulse.alice",
                "g.uk.fps.bob",
                condHex1,
                preHex1,
                new BigDecimal("10000.00"),
                "USD",
                new BigDecimal("7842.10"),
                "GBP",
                new BigDecimal("17.35"),
                hops1,
                now - 120_000L,
                "FULFILLED"
        ));

        // Seed Packet 2: Corporate Treasury USD -> London Supplier GBP (ACTIVE LOCKED awaiting pre-image)
        byte[] pre2 = new byte[32];
        secureRandom.nextBytes(pre2);
        String preHex2 = bytesToHex(pre2);
        String condHex2 = sha256Hex(pre2);

        List<IlpHopRecord> hops2 = List.of(
                new IlpHopRecord(1, "HTLC-5004", "LEDGER-USD-CORE", "g.us.treasury.corp", "g.connector.titan",
                        new BigDecimal("25000.00"), "USD", new BigDecimal("25.00"), now + 3 * SAFETY_MARGIN_MS, HtlcContractStatus.LOCKED, null),
                new IlpHopRecord(2, "HTLC-5005", "LEDGER-EUR-CBDC", "g.connector.titan", "g.connector.apex",
                        new BigDecimal("22975.00"), "EUR", new BigDecimal("18.38"), now + 2 * SAFETY_MARGIN_MS, HtlcContractStatus.LOCKED, null),
                new IlpHopRecord(3, "HTLC-5006", "LEDGER-GBP-FASTER", "g.connector.apex", "g.uk.supplier.london",
                        new BigDecimal("19605.25"), "GBP", BigDecimal.ZERO, now + SAFETY_MARGIN_MS, HtlcContractStatus.LOCKED, null)
        );

        packets.put("ILP-PACKET-1002", new IlpPaymentPacket(
                "ILP-PACKET-1002",
                "g.us.treasury.corp",
                "g.uk.supplier.london",
                condHex2,
                preHex2, // stored in memory for interactive demo reveal
                new BigDecimal("25000.00"),
                "USD",
                new BigDecimal("19605.25"),
                "GBP",
                new BigDecimal("43.38"),
                hops2,
                now,
                "PREPARED"
        ));

        log.info("Initialized Interledger Service: Seeded 2 multi-hop ILP packets (1 FULFILLED, 1 LOCKED).");
    }

    /**
     * Prepares a new multi-hop Interledger payment packet and locks HTLC collateral.
     */
    public synchronized IlpPaymentPacket prepareTransfer(PrepareIlpTransferRequest req) {
        if (req.amount() == null || req.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Amount must be greater than zero");
        }

        // 1. Generate random 32-byte Pre-image Secret (S) and SHA-256 Condition Hash (H)
        byte[] preimageBytes = new byte[32];
        secureRandom.nextBytes(preimageBytes);
        String preimageHex = bytesToHex(preimageBytes);
        String conditionHashHex = sha256Hex(preimageBytes);

        String packetId = "ILP-PACKET-" + packetCounter.incrementAndGet();
        long now = getCurrentTimeMs();

        // 2. Build multi-hop routing hops with descending cascading timelocks
        List<IlpHopRecord> hops = new ArrayList<>();
        BigDecimal totalFees = BigDecimal.ZERO;

        if ("USD".equalsIgnoreCase(req.sourceCurrency()) && "GBP".equalsIgnoreCase(req.destinationCurrency())) {
            // 3-hop route: USD -> EUR -> GBP
            long t1 = now + 3 * SAFETY_MARGIN_MS;
            long t2 = now + 2 * SAFETY_MARGIN_MS;
            long t3 = now + SAFETY_MARGIN_MS;

            BigDecimal hop1Amount = req.amount();
            BigDecimal hop1Fee = hop1Amount.multiply(new BigDecimal("0.0010"), MC).setScale(2, RoundingMode.HALF_UP); // 0.10%

            BigDecimal hop2Amount = hop1Amount.subtract(hop1Fee).multiply(new BigDecimal("0.9200"), MC).setScale(2, RoundingMode.HALF_UP);
            BigDecimal hop2Fee = hop2Amount.multiply(new BigDecimal("0.0008"), MC).setScale(2, RoundingMode.HALF_UP); // 0.08%

            BigDecimal hop3Amount = hop2Amount.subtract(hop2Fee).multiply(new BigDecimal("0.8540"), MC).setScale(2, RoundingMode.HALF_UP);

            totalFees = hop1Fee.add(hop2Fee.multiply(new BigDecimal("1.0870"), MC)).setScale(2, RoundingMode.HALF_UP);

            hops.add(new IlpHopRecord(1, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-USD-CORE", req.originatorAddress(), "g.connector.titan", hop1Amount, "USD", hop1Fee, t1, HtlcContractStatus.LOCKED, null));
            hops.add(new IlpHopRecord(2, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-EUR-CBDC", "g.connector.titan", "g.connector.apex", hop2Amount, "EUR", hop2Fee, t2, HtlcContractStatus.LOCKED, null));
            hops.add(new IlpHopRecord(3, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-GBP-FASTER", "g.connector.apex", req.destinationAddress(), hop3Amount, "GBP", BigDecimal.ZERO, t3, HtlcContractStatus.LOCKED, null));
        } else if ("USD".equalsIgnoreCase(req.sourceCurrency()) && "INR".equalsIgnoreCase(req.destinationCurrency())) {
            // 2-hop route: USD -> INR via Zenith
            long t1 = now + 2 * SAFETY_MARGIN_MS;
            long t2 = now + SAFETY_MARGIN_MS;

            BigDecimal hop1Amount = req.amount();
            BigDecimal hop1Fee = hop1Amount.multiply(new BigDecimal("0.0012"), MC).setScale(2, RoundingMode.HALF_UP); // 0.12%
            BigDecimal hop2Amount = hop1Amount.subtract(hop1Fee).multiply(new BigDecimal("83.5000"), MC).setScale(2, RoundingMode.HALF_UP);
            totalFees = hop1Fee;

            hops.add(new IlpHopRecord(1, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-USD-CORE", req.originatorAddress(), "g.connector.zenith", hop1Amount, "USD", hop1Fee, t1, HtlcContractStatus.LOCKED, null));
            hops.add(new IlpHopRecord(2, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-INR-UPI", "g.connector.zenith", req.destinationAddress(), hop2Amount, "INR", BigDecimal.ZERO, t2, HtlcContractStatus.LOCKED, null));
        } else {
            // Standard 2-hop route USD -> EUR
            long t1 = now + 2 * SAFETY_MARGIN_MS;
            long t2 = now + SAFETY_MARGIN_MS;

            BigDecimal hop1Amount = req.amount();
            BigDecimal hop1Fee = hop1Amount.multiply(new BigDecimal("0.0010"), MC).setScale(2, RoundingMode.HALF_UP);
            BigDecimal hop2Amount = hop1Amount.subtract(hop1Fee).multiply(new BigDecimal("0.9200"), MC).setScale(2, RoundingMode.HALF_UP);
            totalFees = hop1Fee;

            hops.add(new IlpHopRecord(1, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-USD-CORE", req.originatorAddress(), "g.connector.titan", hop1Amount, "USD", hop1Fee, t1, HtlcContractStatus.LOCKED, null));
            hops.add(new IlpHopRecord(2, "HTLC-" + contractCounter.incrementAndGet(), "LEDGER-EUR-CBDC", "g.connector.titan", req.destinationAddress(), hop2Amount, "EUR", BigDecimal.ZERO, t2, HtlcContractStatus.LOCKED, null));
        }

        BigDecimal destinationAmount = hops.get(hops.size() - 1).lockedAmount();
        String destinationCurrency = hops.get(hops.size() - 1).currency();

        IlpPaymentPacket packet = new IlpPaymentPacket(
                packetId,
                req.originatorAddress(),
                req.destinationAddress(),
                conditionHashHex,
                preimageHex,
                req.amount(),
                req.sourceCurrency(),
                destinationAmount,
                destinationCurrency,
                totalFees,
                hops,
                now,
                "PREPARED"
        );

        packets.put(packetId, packet);
        log.info("Prepared ILP Transfer Packet: [{} | {} -> {} | In: {} {} | Out: {} {} | Hops: {} | Condition: {}]",
                packetId, req.originatorAddress(), req.destinationAddress(), req.amount(), req.sourceCurrency(), destinationAmount, destinationCurrency, hops.size(), conditionHashHex);

        return packet;
    }

    /**
     * Atomically fulfills the Interledger packet across all hops using the revealed SHA-256 pre-image secret.
     */
    public synchronized IlpPaymentPacket fulfillTransfer(FulfillIlpTransferRequest req) {
        IlpPaymentPacket packet = packets.get(req.packetId());
        if (packet == null) {
            throw new IllegalArgumentException("Packet not found: " + req.packetId());
        }
        if (!"PREPARED".equalsIgnoreCase(packet.status())) {
            throw new IllegalStateException("Packet is not in PREPARED state: " + packet.status());
        }

        // 1. Verify SHA-256(preimage) == conditionHashHex
        String calculatedCondition = sha256Hex(hexToBytes(req.preimageHex()));
        if (!calculatedCondition.equalsIgnoreCase(packet.conditionHashHex())) {
            log.error("Cryptographic Invariant Breach: Invalid pre-image presented for packet {}. Expected: {}, Calculated: {}",
                    req.packetId(), packet.conditionHashHex(), calculatedCondition);
            throw new IllegalArgumentException("Cryptographic condition mismatch. Invalid pre-image secret.");
        }

        long now = getCurrentTimeMs();

        // 2. Check timelock expiration across all hops
        for (IlpHopRecord hop : packet.hops()) {
            if (now >= hop.timelockEpochMs()) {
                throw new IllegalStateException("Timelock expired on hop " + hop.hopIndex() + " (" + hop.contractId() + "). Cannot fulfill.");
            }
        }

        // 3. Atomically fulfill in reverse order (Hop N down to Hop 1)
        List<IlpHopRecord> fulfilledHops = new ArrayList<>();
        for (int i = packet.hops().size() - 1; i >= 0; i--) {
            IlpHopRecord hop = packet.hops().get(i);
            fulfilledHops.add(0, new IlpHopRecord(
                    hop.hopIndex(),
                    hop.contractId(),
                    hop.ledgerId(),
                    hop.senderAddress(),
                    hop.receiverAddress(),
                    hop.lockedAmount(),
                    hop.currency(),
                    hop.connectorFee(),
                    hop.timelockEpochMs(),
                    HtlcContractStatus.FULFILLED,
                    now
            ));
            log.info("Atomically Settled Hop {} [{} | Released {} {} to {}]",
                    hop.hopIndex(), hop.contractId(), hop.lockedAmount(), hop.currency(), hop.receiverAddress());
        }

        IlpPaymentPacket fulfilledPacket = new IlpPaymentPacket(
                packet.packetId(),
                packet.originatorAddress(),
                packet.destinationAddress(),
                packet.conditionHashHex(),
                req.preimageHex(),
                packet.totalSourceAmount(),
                packet.sourceCurrency(),
                packet.destinationAmount(),
                packet.destinationCurrency(),
                packet.totalConnectorFees(),
                fulfilledHops,
                packet.createdAtEpochMs(),
                "FULFILLED"
        );

        packets.put(packet.packetId(), fulfilledPacket);
        log.info("Interledger Packet {} ATOMICALLY FULFILLED across {} hops!", packet.packetId(), fulfilledHops.size());
        return fulfilledPacket;
    }

    /**
     * Sweeps expired HTLCs and automatically refunds escrowed collateral.
     */
    public synchronized List<IlpPaymentPacket> sweepExpiredContracts() {
        long now = getCurrentTimeMs();
        List<IlpPaymentPacket> refundedPackets = new ArrayList<>();

        for (Map.Entry<String, IlpPaymentPacket> entry : packets.entrySet()) {
            IlpPaymentPacket p = entry.getValue();
            if ("PREPARED".equalsIgnoreCase(p.status())) {
                boolean hasExpiredHop = false;
                for (IlpHopRecord hop : p.hops()) {
                    if (now >= hop.timelockEpochMs()) {
                        hasExpiredHop = true;
                        break;
                    }
                }

                if (hasExpiredHop) {
                    List<IlpHopRecord> refundedHops = new ArrayList<>();
                    for (IlpHopRecord hop : p.hops()) {
                        refundedHops.add(new IlpHopRecord(
                                hop.hopIndex(),
                                hop.contractId(),
                                hop.ledgerId(),
                                hop.senderAddress(),
                                hop.receiverAddress(),
                                hop.lockedAmount(),
                                hop.currency(),
                                hop.connectorFee(),
                                hop.timelockEpochMs(),
                                HtlcContractStatus.EXPIRED_REFUNDED,
                                null
                        ));
                        log.warn("HTLC TIMELOCK EXPIRED: [{} | Contract: {} | Refunded {} {} back to {}]",
                                p.packetId(), hop.contractId(), hop.lockedAmount(), hop.currency(), hop.senderAddress());
                    }

                    IlpPaymentPacket refunded = new IlpPaymentPacket(
                            p.packetId(),
                            p.originatorAddress(),
                            p.destinationAddress(),
                            p.conditionHashHex(),
                            p.preimageHex(),
                            p.totalSourceAmount(),
                            p.sourceCurrency(),
                            p.destinationAmount(),
                            p.destinationCurrency(),
                            p.totalConnectorFees(),
                            refundedHops,
                            p.createdAtEpochMs(),
                            "EXPIRED_REFUNDED"
                    );

                    packets.put(p.packetId(), refunded);
                    refundedPackets.add(refunded);
                }
            }
        }

        return refundedPackets;
    }

    /**
     * Fast-forwards simulated time to trigger timelock expiration testing.
     */
    public synchronized void advanceSimulatedTime(long deltaMs) {
        this.simulatedTimeOffsetMs += deltaMs;
        log.warn("Advanced simulated Interledger time by {} ms. Total offset: {} ms", deltaMs, simulatedTimeOffsetMs);
    }

    public long getCurrentTimeMs() {
        return System.currentTimeMillis() + simulatedTimeOffsetMs;
    }

    public List<IlpPaymentPacket> getAllPackets() {
        List<IlpPaymentPacket> list = new ArrayList<>(packets.values());
        list.sort(Comparator.comparing(IlpPaymentPacket::createdAtEpochMs).reversed());
        return list;
    }

    public Optional<IlpPaymentPacket> getPacket(String packetId) {
        return Optional.ofNullable(packets.get(packetId));
    }

    // Cryptographic Helpers
    public static String sha256Hex(byte[] input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input);
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 algorithm unavailable", e);
        }
    }

    public static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    public static byte[] hexToBytes(String hex) {
        int len = hex.length();
        byte[] data = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            data[i / 2] = (byte) ((Character.digit(hex.charAt(i), 16) << 4)
                    + Character.digit(hex.charAt(i + 1), 16));
        }
        return data;
    }
}
