package com.paypulse.research.tla.model.dto;

import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransitionAuditDto {
    private String transitionId;
    private String paymentId;
    private PaymentState fromState;
    private PaymentState toState;
    private PaymentAction action;
    private Long transitionEpochMs;
    private boolean invariantCheckPassed;
    private String correlationId;
}
