package com.paypulse.frontier.flowscore.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "flowscore_profiles")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FlowScoreProfileEntity {

    @Id
    @Column(length = 64)
    private String profileId;

    @Column(nullable = false, unique = true, length = 64)
    private String userId;

    @Column(nullable = false, length = 128)
    private String userName;

    @Column(nullable = false, length = 32)
    private String employmentType;

    @Column(nullable = false)
    private Integer latestFlowScore;

    @Column(nullable = false, length = 32)
    private String latestCreditTier;

    @Column(nullable = false, precision = 19, scale = 4)
    private BigDecimal recommendedCreditLimit;

    @Column(nullable = false)
    private Instant lastAssessedAt;

    @Column(nullable = false)
    private Instant createdAt;
}
