package com.paypulse.research.atomic.model.dto;

import com.paypulse.research.atomic.model.enums.SettlementType;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SettlementReceiptDto {
    private String receiptId;
    private String escrowId;
    private String recipientAccount;
    private BigDecimal settledAmountUsd;
    private Long settlementEpochMs;
    private SettlementType settlementType;
    private String proofDigest;
    private String txReference;
    private boolean isIdempotentReplay;
    private String correlationId;
}
