package com.paypulse.research.tla.model.entity;

import com.paypulse.research.tla.model.enums.PaymentState;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "tla_payments")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PaymentLifecycleEntity {

    @Id
    @Column(name = "payment_id", length = 64, nullable = false)
    private String paymentId;

    @Column(name = "idempotency_key", length = 64, nullable = false, unique = true)
    private String idempotencyKey;

    @Column(name = "debtor_account", length = 64, nullable = false)
    private String debtorAccount;

    @Column(name = "creditor_account", length = 64, nullable = false)
    private String creditorAccount;

    @Column(name = "amount_usd", precision = 19, scale = 4, nullable = false)
    private BigDecimal amountUsd;

    @Enumerated(EnumType.STRING)
    @Column(name = "state", length = 32, nullable = false)
    private PaymentState state;

    @Column(name = "auth_expired", nullable = false)
    private boolean authExpired;

    @Column(name = "capture_count", nullable = false)
    private int captureCount;

    @Column(name = "auth_expiry_epoch_ms", nullable = false)
    private Long authExpiryEpochMs;

    @Column(name = "created_epoch_ms", nullable = false)
    private Long createdEpochMs;

    @Column(name = "updated_epoch_ms", nullable = false)
    private Long updatedEpochMs;

    @Column(name = "settled_epoch_ms")
    private Long settledEpochMs;

    @Column(name = "correlation_id", length = 64)
    private String correlationId;
}
