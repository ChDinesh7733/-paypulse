package com.paypulse.frontier.sce.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementLeg {

    public enum LegType {
        DEBIT_SOURCE_RESERVE,
        FX_ORACLE_CONVERSION,
        CREDIT_DESTINATION,
        PROTOCOL_FEE_CAPTURE
    }

    public enum LegStatus {
        PENDING,
        LOCKED,
        EXECUTED,
        COMPENSATED,
        FAILED
    }

    private int legIndex;
    private RailType railType;
    private LegType legType;
    private BigDecimal amount;
    private String currency;
    private LegStatus status;
    private String executionTxHash;
    private String failureReason;
    private long timestamp;
}
