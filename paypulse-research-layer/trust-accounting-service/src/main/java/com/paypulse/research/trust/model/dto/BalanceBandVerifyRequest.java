package com.paypulse.research.trust.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BalanceBandVerifyRequest {

    @NotBlank(message = "participantId is mandatory")
    private String participantId;

    @NotBlank(message = "commitmentHash is mandatory")
    private String commitmentHash;

    @NotNull(message = "balance is mandatory")
    @DecimalMin(value = "0.00", message = "balance cannot be negative")
    private BigDecimal balance;

    @NotBlank(message = "blindingFactorHex is mandatory")
    private String blindingFactorHex;

    @NotNull(message = "bandLowerUsd is mandatory")
    private BigDecimal bandLowerUsd;

    @NotNull(message = "bandUpperUsd is mandatory")
    private BigDecimal bandUpperUsd;
}
