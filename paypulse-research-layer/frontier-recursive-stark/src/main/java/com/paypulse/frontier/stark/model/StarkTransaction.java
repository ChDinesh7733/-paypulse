package com.paypulse.frontier.stark.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StarkTransaction {
    private String txId;
    private String idempotencyKey;
    private String senderAccount;
    private String recipientAccount;
    private BigDecimal amount;
    private String currency;
    private long nonce;
    private String signature;
    private long timestamp;
}
