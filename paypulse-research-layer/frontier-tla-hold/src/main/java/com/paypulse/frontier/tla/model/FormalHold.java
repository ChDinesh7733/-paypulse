package com.paypulse.frontier.tla.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Domain model of a machine-checked authorization hold.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormalHold implements Serializable {

    private String holdId;
    private String accountId;
    private String merchantId;
    private String currency;
    private BigDecimal authorizedAmount;
    private BigDecimal capturedAmount;
    private BigDecimal remainingEscrowAmount;
    private BigDecimal initialCustomerBalance;
    private BigDecimal availableCustomerBalance;
    private HoldState state;
    private Instant expiresAt;
    private Instant createdAt;
    private Instant updatedAt;
}
