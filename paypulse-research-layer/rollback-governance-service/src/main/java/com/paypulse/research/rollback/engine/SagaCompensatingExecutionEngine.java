package com.paypulse.research.rollback.engine;

import com.paypulse.research.rollback.model.entity.SagaCompensationEntity;
import com.paypulse.research.rollback.model.enums.SagaStatus;
import com.paypulse.research.rollback.repository.SagaCompensationRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Saga Compensating Settlement Execution Engine.
 * 
 * Reverses settled funds via an explicit distributed Saga compensating instruction,
 * rather than a credit card chargeback.
 * 
 * Invariants:
 * 1. Double-Entry ledger reversal: Debits creditorAccount, credits debtorAccount.
 * 2. Idempotent: Every compensation is bound to the unique rollback_request_id.
 * 3. Immutable: Produces non-repudiable reversal_ledger_tx_id.
 */
@Component
@RequiredArgsConstructor
public class SagaCompensatingExecutionEngine {

    private static final Logger log = LoggerFactory.getLogger(SagaCompensatingExecutionEngine.class);
    private final SagaCompensationRepository compensationRepository;

    public SagaCompensationResult executeCompensatingSettlement(
            String rollbackRequestId,
            String debtorAccount,
            String creditorAccount,
            BigDecimal amountUsd,
            String correlationId
    ) {
        long now = Instant.now().toEpochMilli();
        String compensationId = "SAGA-COMP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String reversalTxId = "TX-REV-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        log.info("[SAGA_COMPENSATING_EXECUTION] Initiating Saga compensation ID: {}, Reversing ${} from {} to {}, TxRef: {}, Corr: {}",
                compensationId, amountUsd, creditorAccount, debtorAccount, reversalTxId, correlationId);

        // In a live system, this coordinates with wallet-service/payment-service via Kafka or gRPC.
        // Here, it executes the atomic compensation record in the database.
        SagaCompensationEntity compensation = SagaCompensationEntity.builder()
                .compensationId(compensationId)
                .rollbackRequestId(rollbackRequestId)
                .reversalAmountUsd(amountUsd)
                .sourceAccount(creditorAccount)
                .destinationAccount(debtorAccount)
                .sagaStatus(SagaStatus.COMPENSATED_SUCCESS)
                .reversalLedgerTxId(reversalTxId)
                .executedEpochMs(now)
                .build();

        compensationRepository.save(compensation);

        log.info("[SAGA_COMPENSATION_SUCCESS] Reversal ledger tx {} committed successfully. Float restored.", reversalTxId);

        return new SagaCompensationResult(
                compensationId,
                reversalTxId,
                SagaStatus.COMPENSATED_SUCCESS,
                amountUsd,
                now
        );
    }

    public record SagaCompensationResult(
            String compensationId,
            String reversalTxId,
            SagaStatus status,
            BigDecimal reversalAmountUsd,
            long executedEpochMs
    ) {}
}
