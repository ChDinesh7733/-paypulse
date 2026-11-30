package com.paypulse.research.tla.model.entity;

import com.paypulse.research.tla.model.enums.PaymentAction;
import com.paypulse.research.tla.model.enums.PaymentState;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "tla_payment_transitions")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentTransitionAuditEntity {

    @Id
    @Column(name = "transition_id", length = 64, nullable = false)
    private String transitionId;

    @Column(name = "payment_id", length = 64, nullable = false)
    private String paymentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "from_state", length = 32, nullable = false)
    private PaymentState fromState;

    @Enumerated(EnumType.STRING)
    @Column(name = "to_state", length = 32, nullable = false)
    private PaymentState toState;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", length = 64, nullable = false)
    private PaymentAction action;

    @Column(name = "transition_epoch_ms", nullable = false)
    private Long transitionEpochMs;

    @Column(name = "invariant_check_passed", nullable = false)
    private boolean invariantCheckPassed;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
