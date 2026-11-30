package com.paypulse.research.atomic.model.entity;

import com.paypulse.research.atomic.model.enums.SettlementType;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "escrow_settlement_receipts")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EscrowSettlementReceiptEntity {

    @Id
    @Column(name = "receipt_id", length = 64, nullable = false)
    private String receiptId;

    @Column(name = "escrow_id", length = 64, nullable = false)
    private String escrowId;

    @Column(name = "recipient_account", length = 64, nullable = false)
    private String recipientAccount;

    @Column(name = "settled_amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal settledAmountUsd;

    @Column(name = "settlement_epoch_ms", nullable = false)
    private Long settlementEpochMs;

    @Enumerated(EnumType.STRING)
    @Column(name = "settlement_type", length = 32, nullable = false)
    private SettlementType settlementType;

    @Column(name = "proof_digest", length = 64, nullable = false)
    private String proofDigest;

    @Column(name = "tx_reference", length = 64, nullable = false)
    private String txReference;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
