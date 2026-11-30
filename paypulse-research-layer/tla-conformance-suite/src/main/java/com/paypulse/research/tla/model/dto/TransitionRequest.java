package com.paypulse.research.tla.model.dto;

import com.paypulse.research.tla.model.enums.PaymentAction;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class TransitionRequest {

    @NotNull(message = "action is required")
    private PaymentAction action;

    private String idempotencyKey;
}
