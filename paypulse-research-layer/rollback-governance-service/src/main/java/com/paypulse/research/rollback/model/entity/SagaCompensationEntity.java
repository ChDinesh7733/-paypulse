package com.paypulse.research.rollback.model.entity;

import com.paypulse.research.rollback.model.enums.SagaStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "saga_compensations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SagaCompensationEntity {

    @Id
    @Column(name = "compensation_id", length = 64)
    private String compensationId;

    @Column(name = "rollback_request_id", length = 64, nullable = false)
    private String rollbackRequestId;

    @Column(name = "reversal_amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal reversalAmountUsd;

    @Column(name = "source_account", length = 64, nullable = false)
    private String sourceAccount;

    @Column(name = "destination_account", length = 64, nullable = false)
    private String destinationAccount;

    @Enumerated(EnumType.STRING)
    @Column(name = "saga_status", length = 32, nullable = false)
    private SagaStatus sagaStatus;

    @Column(name = "reversal_ledger_tx_id", length = 64, nullable = false)
    private String reversalLedgerTxId;

    @Column(name = "executed_epoch_ms", nullable = false)
    private Long executedEpochMs;
}
