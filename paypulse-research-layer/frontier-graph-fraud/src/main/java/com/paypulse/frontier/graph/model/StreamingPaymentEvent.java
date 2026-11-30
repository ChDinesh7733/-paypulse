package com.paypulse.frontier.graph.model;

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
 * Incoming streaming payment event to be ingested and evaluated against the transaction graph.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StreamingPaymentEvent implements Serializable {

    @NotBlank(message = "transactionId is mandatory")
    private String transactionId;

    @NotBlank(message = "sourceAccountId is mandatory")
    private String sourceAccountId;

    @NotBlank(message = "targetAccountId is mandatory")
    private String targetAccountId;

    @NotBlank(message = "currency is mandatory")
    private String currency;

    @NotNull(message = "amount is mandatory")
    @DecimalMin(value = "0.01", message = "Amount must be strictly positive")
    private BigDecimal amount;

    @Builder.Default
    private Instant timestamp = Instant.now();
}
