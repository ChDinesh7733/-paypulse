package com.paypulse.research.batch.model.dto;

import com.paypulse.research.batch.model.enums.SettlementRail;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentItemDto {

    @NotBlank(message = "paymentId is required")
    private String paymentId;

    @NotBlank(message = "debtorAccount is required")
    private String debtorAccount;

    @NotBlank(message = "creditorAccount is required")
    private String creditorAccount;

    @NotNull(message = "amountUsd is required")
    @DecimalMin(value = "0.01", message = "amountUsd must be positive")
    private BigDecimal amountUsd;

    private SettlementRail rail;
}
