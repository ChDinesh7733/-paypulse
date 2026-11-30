package com.paypulse.frontier.tla.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "model_check_reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ModelCheckReportEntity {

    @Id
    @Column(length = 64)
    private String reportId;

    @Column(nullable = false)
    private Integer initialBalance;

    @Column(nullable = false)
    private Integer maxHoldAmount;

    @Column(nullable = false)
    private Integer totalStatesExplored;

    @Column(nullable = false)
    private Integer distinctStatesCount;

    @Column(nullable = false)
    private Integer maxDepthReached;

    @Column(nullable = false)
    private Integer transitionsEvaluated;

    @Column(nullable = false)
    private Integer invariantViolationsCount;

    @Column(nullable = false)
    private Boolean provedSafe;

    @Column(nullable = false)
    private Double explorationDurationMs;

    @Column(nullable = false)
    private Instant evaluatedAt;

    @Column(nullable = false, length = 2048)
    private String formalProofSummary;
}
