package com.paypulse.research.batch.model.dto;

import com.paypulse.research.batch.model.enums.SettlementRail;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateBatchRequest {

    @NotEmpty(message = "payments list must not be empty")
    @Valid
    private List<PaymentItemDto> payments;

    @NotNull(message = "Settlement rail is required")
    private SettlementRail rail;

    /**
     * Optional custom ML-DSA-65 private key hex.
     * If not provided, the authority key pair configured in the service will be used.
     */
    private String privateKeyHex;
}
