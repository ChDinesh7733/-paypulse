package com.paypulse.frontier.tla.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "formal_holds")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormalHoldEntity {

    @Id
    @Column(length = 64)
    private String holdId;

    @Column(nullable = false, length = 64)
    private String accountId;

    @Column(nullable = false, length = 64)
    private String merchantId;

    @Column(nullable = false, length = 12)
    private String currency;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal authorizedAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal capturedAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal remainingHeldAmount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal initialCustomerBalance;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal availableCustomerBalance;

    @Column(nullable = false, length = 32)
    private String currentState;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private Instant lastTransitionAt;
}
