package com.paypulse.frontier.flowscore.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "underwriting_assessments")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UnderwritingAssessmentEntity {

    @Id
    @Column(length = 64)
    private String assessmentId;

    @Column(nullable = false, length = 64)
    private String userId;

    @Column(nullable = false)
    private Integer flowScore;

    @Column(nullable = false, length = 32)
    private String creditTier;

    @Column(nullable = false, length = 32)
    private String decision;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal maxCreditLimit;

    @Column(nullable = false)
    private Double inflowRegularityScore;

    @Column(nullable = false)
    private Double bufferDays;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal netSavings;

    @Column(nullable = false)
    private Integer nsfIncidentsCount;

    @Column(length = 2048)
    private String explainabilitySummary;

    @Column(nullable = false)
    private Double evaluationLatencyMs;

    @Column(nullable = false)
    private Instant assessedAt;
}
