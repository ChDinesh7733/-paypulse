package com.paypulse.frontier.trust.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "node_trust_scores")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NodeTrustEntity {

    @Id
    @Column(length = 16)
    private String nodeId;

    @Column(nullable = false)
    private Double trustScore;

    @Column(nullable = false)
    private Integer successfulCommits;

    @Column(nullable = false)
    private Integer byzantineFaultCount;

    @Column(nullable = false, length = 32)
    private String status;

    private Instant lastPenalizedAt;

    @Column(nullable = false)
    private Instant updatedAt;
}
