package com.paypulse.frontier.tla.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "hold_transition_audits")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HoldTransitionAuditEntity {

    @Id
    @Column(length = 64)
    private String auditId;

    @Column(nullable = false, length = 64)
    private String holdId;

    @Column(nullable = false, length = 32)
    private String action;

    @Column(nullable = false, length = 32)
    private String fromState;

    @Column(nullable = false, length = 32)
    private String toState;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal deltaAmount;

    @Column(nullable = false)
    private Boolean balancePreservationProved;

    @Column(nullable = false)
    private Double transitionLatencyMs;

    @Column(nullable = false)
    private Instant transitionedAt;
}
