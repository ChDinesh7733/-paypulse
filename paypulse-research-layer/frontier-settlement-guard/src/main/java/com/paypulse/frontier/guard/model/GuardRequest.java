package com.paypulse.frontier.guard.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

/**
 * Proposed settlement parameters submitted to the SMT solver prior to ledger commit.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GuardRequest {

    @NotBlank(message = "transactionId is mandatory")
    private String transactionId;

    @NotBlank(message = "senderAccountId is mandatory")
    private String senderAccountId;

    @NotBlank(message = "receiverAccountId is mandatory")
    private String receiverAccountId;

    @NotBlank(message = "currency is mandatory")
    @Builder.Default
    private String currency = "INR";

    @NotNull(message = "senderInitialBalance is mandatory")
    private BigDecimal senderInitialBalance;

    @NotNull(message = "receiverInitialBalance is mandatory")
    private BigDecimal receiverInitialBalance;

    @NotNull(message = "grossAmount is mandatory")
    @DecimalMin(value = "0.01", message = "grossAmount must be greater than zero")
    private BigDecimal grossAmount;

    @Builder.Default
    private BigDecimal feeAmount = BigDecimal.ZERO;

    // Optional mandate spending caps (for VAM / Agent checks)
    private BigDecimal singleMandateCap;
    private BigDecimal dailyCumulativeSpent;
    private BigDecimal dailyMandateCap;

    // Specific invariants to check (defaults to ALL if omitted)
    private List<InvariantType> invariants;
}
