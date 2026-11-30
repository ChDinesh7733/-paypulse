package com.paypulse.research.atomic.model.dto;

import com.paypulse.research.atomic.model.enums.EscrowStatus;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RefundResponseDto {
    private String escrowId;
    private EscrowStatus status;
    private String refundedToAccount;
    private BigDecimal refundedAmountUsd;
    private String refundReceiptId;
    private Long refundEpochMs;
    private String txReference;
    private String correlationId;
}
