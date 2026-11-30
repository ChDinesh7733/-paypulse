package com.paypulse.research.trust.model.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class NullifierSpendRequest {

    @NotBlank(message = "nullifierHash is mandatory")
    @Size(min = 64, max = 64, message = "nullifierHash must be a 64-character SHA-256 hex string")
    private String nullifierHash;

    @NotBlank(message = "commitmentHash is mandatory")
    @Size(min = 64, max = 64, message = "commitmentHash must be a 64-character SHA-256 hex string")
    private String commitmentHash;

    @NotBlank(message = "spentByAccount is mandatory")
    private String spentByAccount;

    @NotNull(message = "amountUsd is mandatory")
    @DecimalMin(value = "0.01", message = "amountUsd must be greater than zero")
    private BigDecimal amountUsd;

    @NotBlank(message = "txReference is mandatory")
    private String txReference;
}
