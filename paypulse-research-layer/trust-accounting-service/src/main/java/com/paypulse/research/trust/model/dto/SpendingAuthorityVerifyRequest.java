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
public class SpendingAuthorityVerifyRequest {

    @NotBlank(message = "authorityId is mandatory")
    private String authorityId;

    @NotBlank(message = "payloadBytesHex is mandatory (hex representation of authorized message)")
    private String payloadBytesHex;

    @NotBlank(message = "signatureHex is mandatory (128-char hex of 64-byte Ed25519 signature)")
    private String signatureHex;

    @NotNull(message = "amountUsd is mandatory")
    @DecimalMin(value = "0.01", message = "amountUsd must be greater than zero")
    private BigDecimal amountUsd;
}
