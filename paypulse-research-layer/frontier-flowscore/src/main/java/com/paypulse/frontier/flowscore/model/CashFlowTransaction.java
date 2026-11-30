package com.paypulse.frontier.flowscore.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CashFlowTransaction implements Serializable {

    private String transactionId;
    private String userId;
    private String direction; // INFLOW, OUTFLOW
    private BigDecimal amount;
    private String category;  // SALARY, CLIENT_PAYMENT, RENT, UTILITIES, DISCRETIONARY, OVERDRAFT_FEE
    private BigDecimal postBalance;
    private Instant timestamp;
}
