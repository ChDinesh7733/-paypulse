package com.paypulse.frontier.graph.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "fraud_rings_detected")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudRingEntity {

    @Id
    @Column(length = 64)
    private String ringId;

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String cyclePathJson;

    @Column(nullable = false)
    private Integer hopCount;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal totalVolume;

    @Column(nullable = false)
    private Double recirculationRatio;

    @Column(nullable = false)
    private Long durationSeconds;

    @Column(nullable = false)
    private Double riskScore;

    @Column(nullable = false, length = 32)
    private String severity;

    @Column(nullable = false, length = 32)
    private String actionTaken;

    @Column(nullable = false)
    private Instant detectedAt;
}
