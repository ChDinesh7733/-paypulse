package com.paypulse.frontier.trust.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "byzantine_incidents")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ByzantineIncidentEntity {

    @Id
    @Column(length = 64)
    private String id;

    @Column(nullable = false, length = 16)
    private String nodeId;

    @Column(nullable = false, length = 32)
    private String faultType;

    private Long blockHeight;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String evidenceSummary;

    @Column(nullable = false)
    private Double penaltyApplied;

    @Column(nullable = false)
    private Double newTrustScore;

    @Column(nullable = false)
    private Instant occurredAt;
}
