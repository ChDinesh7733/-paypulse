package com.paypulse.frontier.graph.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "quarantined_accounts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuarantinedAccountEntity {

    @Id
    @Column(length = 64)
    private String accountId;

    @Column(nullable = false, length = 64)
    private String associatedRingId;

    @Column(nullable = false)
    private Instant quarantinedAt;

    @Column(nullable = false, length = 32)
    private String status;
}
