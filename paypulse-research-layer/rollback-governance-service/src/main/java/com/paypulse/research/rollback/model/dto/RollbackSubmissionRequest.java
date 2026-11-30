package com.paypulse.research.rollback.model.dto;

import com.paypulse.research.rollback.model.enums.EvidenceStandard;
import com.paypulse.research.rollback.model.enums.RollbackCondition;
import com.paypulse.research.rollback.model.enums.TriggerAuthority;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RollbackSubmissionRequest {

    @NotBlank(message = "idempotencyKey is mandatory")
    private String idempotencyKey;

    @NotNull(message = "triggerAuthority is mandatory")
    private TriggerAuthority triggerAuthority;

    @NotNull(message = "conditionCode is mandatory")
    private RollbackCondition conditionCode;

    @NotNull(message = "evidenceType is mandatory")
    private EvidenceStandard evidenceType;

    @NotBlank(message = "attestationPayloadHex is mandatory")
    private String attestationPayloadHex;

    @NotBlank(message = "attestationSignatureHex is mandatory")
    private String attestationSignatureHex;

    @NotBlank(message = "authorityPublicKeyHex is mandatory")
    private String authorityPublicKeyHex;

    @NotNull(message = "amountUsd is mandatory")
    @DecimalMin(value = "0.01", message = "amountUsd must be greater than zero")
    private BigDecimal amountUsd;

    @NotBlank(message = "debtorAccount is mandatory")
    private String debtorAccount;

    @NotBlank(message = "creditorAccount is mandatory")
    private String creditorAccount;

    @NotNull(message = "paymentTimestampEpochMs is mandatory")
    private Long paymentTimestampEpochMs;
}
