package com.paypulse.frontier.trust.model;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Proposed settlement instruction submitted to the BFT consortium.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionProposal implements Serializable {

    @NotBlank(message = "proposalId is mandatory")
    private String proposalId;

    @NotBlank(message = "senderAccountId is mandatory")
    private String senderAccountId;

    @NotBlank(message = "receiverAccountId is mandatory")
    private String receiverAccountId;

    @NotBlank(message = "currency is mandatory")
    private String currency;

    @NotNull(message = "amount is mandatory")
    @DecimalMin(value = "0.01", message = "Amount must be strictly positive")
    private BigDecimal amount;

    private String memo;

    @Builder.Default
    private Instant clientTimestamp = Instant.now();

    @Builder.Default
    private String clientNonce = java.util.UUID.randomUUID().toString();
}
