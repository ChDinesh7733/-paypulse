package com.paypulse.research.batch.mock;

import com.paypulse.research.batch.model.entity.PaymentBatchEntity;
import com.paypulse.research.batch.model.enums.SettlementRail;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

/**
 * SIMULATED Rail Dispatcher.
 *
 * In production:
 * This component would connect to Federal Reserve FedNow ISO 20022 message gateways (pacs.008 / pacs.002)
 * or The Clearing House (TCH) Real-Time Payments (RTP) network via mutual TLS, HSM client certificates,
 * and AS2 / MQ connectors.
 *
 * Here (research layer):
 * It simulates an atomic dispatch acknowledgement, generates a synthetic rail confirmation ID,
 * and timestamps the execution.
 */
@Component
public class MockRailDispatcher {

    private static final Logger log = LoggerFactory.getLogger(MockRailDispatcher.class);

    public record RailDispatchReceipt(
            String railConfirmationId,
            SettlementRail rail,
            String merkleRootHex,
            long dispatchedTimestampEpochMs,
            boolean acknowledged
    ) {}

    public RailDispatchReceipt dispatchBatch(PaymentBatchEntity batch) {
        String confirmationPrefix = switch (batch.getRail()) {
            case FEDNOW -> "FEDNOW-ACK-";
            case ACH -> "ACH-BATCH-";
            case INTERNAL_BOOK -> "BOOK-TRANS-";
        };

        String confirmationId = confirmationPrefix + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        long now = Instant.now().toEpochMilli();

        log.info("[SIMULATED_RAIL_DISPATCH] Batch {} dispatched to rail {} with confirmationId={}, volume=${}, count={}",
                batch.getBatchId(), batch.getRail(), confirmationId, batch.getTotalVolumeUsd(), batch.getPaymentCount());

        return new RailDispatchReceipt(
                confirmationId,
                batch.getRail(),
                batch.getMerkleRootHex(),
                now,
                true
        );
    }
}
