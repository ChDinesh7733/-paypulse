package com.paypulse.frontier.kya.model;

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
 * Payment instruction submitted by an executing agent accompanied by its KYA delegation chain.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecutionRequest implements Serializable {

    @NotBlank(message = "paymentId is mandatory")
    private String paymentId;

    @NotBlank(message = "senderAccountId is mandatory")
    private String senderAccountId;

    @NotBlank(message = "receiverAccountId is mandatory")
    private String receiverAccountId;

    @NotBlank(message = "currency is mandatory")
    private String currency;

    @NotNull(message = "amount is mandatory")
    @DecimalMin(value = "0.01", message = "Amount must be strictly positive")
    private BigDecimal amount;

    private String merchantCategoryCode; // e.g. "7372" (Software), "6012" (Financial)

    @NotNull(message = "delegationChain is mandatory")
    private DelegationChain delegationChain;

    private String executingAgentSignature;

    @Builder.Default
    private Instant requestTimestamp = Instant.now();

    public String computeExecutionPayload() {
        return String.format("%s|%s|%s|%s|%s|%s",
                paymentId, senderAccountId, receiverAccountId, currency,
                amount != null ? amount.toPlainString() : "0",
                merchantCategoryCode != null ? merchantCategoryCode : "NONE"
        );
    }
}
